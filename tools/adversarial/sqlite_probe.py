"""Real SQLite/schema/kill probe invoked by kotlin.test; not a SQLDelight-driver substitute."""
import pathlib
import re
import sqlite3
import subprocess
import sys
import tempfile
import time

root = pathlib.Path(__file__).resolve().parents[2]
sqlroot = root / 'core/store/src/commonMain/sqldelight/com/ariadne/store/db'
queries = (sqlroot / 'Ariadne.sq').read_text()
# SQLite accepts each statement separately, but SQLDelight cannot generate two
# methods with the same query name. Check this before selecting any statement.
labels = re.findall(r'^([A-Za-z][A-Za-z0-9_]*):\s*$', queries, re.M)
assert len(labels) == len(set(labels)), 'duplicate SQLDelight query names: ' + str([x for x in set(labels) if labels.count(x) > 1])

def query(name):
    return re.search(r'^' + name + r':\s*(.*?);', queries, re.M | re.S).group(1)

def capture_row(cid, trip, day, path, created, state='QUEUED', **overrides):
    """A bind tuple for `insertCapture`, sized from the statement itself.

    The probe used to spell out fourteen positional values for a statement with sixteen
    columns, and then a statement with twenty-six. A tuple written by hand drifts the
    moment a column is added; reading the column list out of `Ariadne.sq` cannot.
    """
    # `--[^\n]*` rather than `--.*` with DOTALL: a greedy dot can span the whole file and
    # the backtracking over ten comment lines takes minutes rather than microseconds.
    columns = re.search(r'insertCapture:\s*(?:--[^\n]*\n)*INSERT INTO capture\(([^)]*)\)', queries).group(1)
    names = [name.strip() for name in columns.split(',')]
    defaults = dict(id=cid, tripId=trip, localDate=day, photoPath=path, createdAt=created,
                    state=state, amountMinor=None, currency=None, merchant=None,
                    extractionConfidence=None, confirmedAt=None, markedNoAmount=0,
                    category=None, note=None, failedAttempts=0, retryNotBefore=None,
                    photoPresent=0, photoHash=None, reimbursable=None, batchEligible=0,
                    integrityReview=None, paymentMethod=None, rateScaled=None, rateDate=None,
                    unsettled=0, rateFrozen=0)
    defaults.update(overrides)
    missing = [name for name in names if name not in defaults]
    assert not missing, 'insertCapture has columns this probe cannot fill: ' + str(missing)
    return tuple(defaults[name] for name in names)

def connect(path):
    db = sqlite3.connect(path)
    db.execute('PRAGMA foreign_keys=ON')
    return db

if len(sys.argv) > 1:
    dbpath, ready, phase = sys.argv[1:]
    db = connect(dbpath)
    db.execute('BEGIN IMMEDIATE')
    db.execute(query('updateCaptureRetry'), (3, 123456, 'c0'))
    db.execute(query('updateCaptureState'), ('FAILED', 'c0'))
    if phase == 'committed': db.commit()
    pathlib.Path(ready).write_text('ready')
    time.sleep(60)
    sys.exit(1)

# Real SQLite upgrade: the eighth migration must preserve existing preferences.
upgrade = sqlite3.connect(':memory:')
for version in range(1, 8):
    upgrade.executescript((sqlroot / f'{version}.sqm').read_text())
upgrade.execute("INSERT OR REPLACE INTO settings(id,baseCurrency,homeCurrency,theme,ocrProvider,displayName,reminderEnabled,reminderHour,reminderMinute,reminderAsked) VALUES(1,'PLN','INR','DARK','NONE','Traveller',1,19,30,1)")
upgrade.executescript((sqlroot / '8.sqm').read_text())
assert upgrade.execute('SELECT baseCurrency,homeCurrency,theme,displayName,reminderHour,appLanguage,preferencesConfirmed,introCompleted FROM settings').fetchone() == ('PLN','INR','DARK','Traveller',19,'',0,0)
upgrade.execute(query('upsertSettings'), ('PLN','JPY','DARK','NONE','Traveller',1,19,30,1,'ja',1,1))
assert upgrade.execute('SELECT homeCurrency,appLanguage,preferencesConfirmed,introCompleted FROM settings').fetchone() == ('JPY','ja',1,1)
# Version ten adds metadata only: legacy policy/payments and amounts remain unchanged.
upgrade.execute("INSERT INTO trip(id,name,startDate,endDate,baseCurrency,homeCurrency) VALUES('legacy','Legacy','2026-01-01','2026-11-28','USD','USD')")
upgrade.execute("INSERT INTO capture(id,tripId,localDate,photoPath,createdAt,state,amountMinor,currency,category) VALUES('legacy-receipt','legacy','2026-01-01','',1,'CONFIRMED',4500,'USD','Lodging')")
upgrade.executescript((sqlroot / '9.sqm').read_text())
upgrade.executescript((sqlroot / '10.sqm').read_text())
assert upgrade.execute('SELECT receiptRequiredCategories,lastPaymentMethod,duplicateWindowMillis FROM trip').fetchone() == ('',None,600000)
assert upgrade.execute('SELECT amountMinor,photoHash,photoPresent,integrityReview,paymentMethod FROM capture').fetchone() == (4500,None,0,None,None)
upgrade.execute("UPDATE trip SET closedAt=123 WHERE id='legacy'")
upgrade.executescript((sqlroot / '11.sqm').read_text())
assert upgrade.execute("SELECT phase,closedAt FROM trip WHERE id='legacy'").fetchone() == ('CLOSED',123)
assert upgrade.execute("SELECT reimbursable,unsettled,batchEligible,rateFrozen FROM capture").fetchone() == (None,0,0,0)
# SQL-level guards are necessary even if a caller passed a stale editable UI snapshot.
upgrade.execute(query('updateCaptureDetails'), (999,'USD','Changed',0,99,'legacy-receipt'))
assert upgrade.execute("SELECT amountMinor FROM capture WHERE id='legacy-receipt'").fetchone() == (4500,)
upgrade.close()

with tempfile.TemporaryDirectory(prefix='ariadne-sqlite-') as directory:
    path = pathlib.Path(directory) / 'ledger.db'
    db = connect(path)
    for migration in sorted(sqlroot.glob('*.sqm'), key=lambda p: int(p.stem)):
        db.executescript(migration.read_text())
    indexes = {row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type='index'")}
    assert 'capture_state_created' in indexes, indexes
    assert 'traveller_trip_fingerprint' in indexes, indexes
    traveller_plan = ' '.join(str(column) for row in db.execute(
        'EXPLAIN QUERY PLAN ' + query('selectTravellerByFingerprint'), ('current', 'code')
    ) for column in row)
    assert 'traveller_trip_fingerprint' in traveller_plan, traveller_plan
    extraction_plan = ' '.join(str(column) for row in db.execute(
        'EXPLAIN QUERY PLAN ' + query('selectExtracting')
    ) for column in row)
    assert 'capture_state_created' in extraction_plan, extraction_plan
    for trip in ('current', 'previous'):
        db.execute(query('insertTrip'), (trip, trip, '2026-01-01', '2026-11-28', 'INR', 'INR', None, '', None, '', None, 600000))
    db.execute("INSERT INTO traveller(id,tripId,name,addedAt,codeFingerprint) VALUES ('friend-a','current','A',1,'fingerprint-a')")
    db.execute("INSERT INTO traveller(id,tripId,name,addedAt,codeFingerprint) VALUES ('friend-b','current','B',2,'fingerprint-b')")
    db.execute("INSERT INTO travellerEntry(id,travellerId,localDate,amountMinor,currency,digest) VALUES ('entry-a','friend-a','2026-01-01',125,'INR',1)")
    db.execute("INSERT INTO travellerEntry(id,travellerId,localDate,amountMinor,currency,digest) VALUES ('entry-b','friend-b','2026-01-01',250,'INR',2)")
    db.execute("INSERT INTO travellerEntry(id,travellerId,localDate,amountMinor,currency,digest) VALUES ('entry-c','friend-b','2026-01-02',375,'INR',3)")
    batched_entries = db.execute(query('selectTravellerEntriesForTrip'), ('current',)).fetchall()
    grouped_entries = {}
    for entry in batched_entries:
        grouped_entries.setdefault(entry[1], []).append(entry)
    assert {traveller: len(entries) for traveller, entries in grouped_entries.items()} == {'friend-a': 1, 'friend-b': 2}
    assert db.execute(query('selectTravellerEntriesForTrip'), ('previous',)).fetchall() == []
    for i in range(5000):
        # Dates are deliberately valid; the first 28 days recur across 11 months.
        day = f'2026-{1 + (i % 300) // 28:02}-{1 + (i % 300) % 28:02}'
        db.execute(query('insertCapture'), capture_row(f'c{i}', 'current', day, f'c{i}.jpg', i))
    db.execute(query('insertCapture'), capture_row('old', 'previous', '2026-01-01', 'old.jpg', -1))
    db.execute(query('recordCaptureEvidence'), ('c0.jpg', 1, -9223372036854775808, 'c0'))
    db.execute(query('recordCaptureReview'), ('v1|saved-facts', 'c0'))
    db.execute(query('recordCapturePayment'), ('CASH', 'c0', 'current'))
    db.execute(query('recordTripPayment'), ('CASH', 'current'))
    db.commit()
    db.close()
    db = connect(path)
    assert db.execute("SELECT photoHash,photoPresent,integrityReview,paymentMethod FROM capture WHERE id='c0'").fetchone() == (-9223372036854775808,1,'v1|saved-facts','CASH')
    assert db.execute("SELECT lastPaymentMethod FROM trip WHERE id='current'").fetchone() == ('CASH',)
    assert db.execute("SELECT lastPaymentMethod FROM trip WHERE id='previous'").fetchone() == (None,)
    assert len(db.execute(query('selectOpenCaptures')).fetchall()) == 5001
    assert all(row[1] == 'current' for row in db.execute(query('selectCapturesForDay'), ('current', '2026-01-01')))
    assert db.execute(query('selectNextExtraction'), (0,)).fetchone()[0] == 'old'
    db.execute(query('updateCaptureState'), ('ARCHIVED', 'old'))
    db.commit()
    db.close()
    for phase in ('uncommitted', 'committed'):
        ready = pathlib.Path(directory) / phase
        child = subprocess.Popen([sys.executable, __file__, str(path), str(ready), phase])
        try:
            deadline = time.monotonic() + 5
            while not ready.exists():
                assert child.poll() is None and time.monotonic() < deadline, 'child failed to reach kill point'
                time.sleep(.01)
            child.kill()
            child.wait(timeout=5)
        finally:
            if child.poll() is None: child.kill(); child.wait()
        db = connect(path)
        row = db.execute('SELECT state, failedAttempts, retryNotBefore FROM capture WHERE id=?', ('c0',)).fetchone()
        assert row == (('FAILED', 3, 123456) if phase == 'committed' else ('QUEUED', 0, None)), row
        assert db.execute('SELECT COUNT(*) FROM capture').fetchone()[0] == 5001
        db.close()
    db = connect(path)
    assert db.execute(query('selectNextExtraction'), (123455,)).fetchone()[0] == 'c1'
    assert db.execute(query('selectNextRetryAt')).fetchone()[0] == 'c0'
    assert db.execute(query('selectNextExtraction'), (123456,)).fetchone()[0] == 'c0'
    db.execute(query('deleteTrip'), ('previous',))
    db.commit()
    assert db.execute('SELECT COUNT(*) FROM capture').fetchone()[0] == 5000
    # Restored records retain rate pins and retry fields, with all writes in one transaction.
    with db:
        db.execute(query('insertCapture'), capture_row('restored', 'current', '2026-01-01', 'restored.jpg', 10,
            state='ARCHIVED', amountMinor=12345, currency='INR', merchant='Cafe',
            extractionConfidence=.9, confirmedAt=11, category='Food', note='Original note'))
        db.execute(query('recordCaptureRate'), (1234567, '2026-01-01', 'restored'))
        db.execute(query('updateCaptureRetry'), (2, 42000, 'restored'))
    assert db.execute("SELECT amountMinor, category, note, rateScaled, rateDate, failedAttempts, retryNotBefore FROM capture WHERE id='restored'").fetchone() == (12345, 'Food', 'Original note', 1234567, '2026-01-01', 2, 42000)
    # Also prove child cleanup with FK enforcement disabled (driver defaults vary).
    db.execute('PRAGMA foreign_keys=OFF')
    db.execute("INSERT INTO traveller(id, tripId, name, addedAt, codeFingerprint) VALUES ('person', 'current', 'Friend', 1, 'code')")
    db.execute("INSERT INTO travellerEntry(id, travellerId, localDate, amountMinor, currency, digest) VALUES ('entry', 'person', '2026-01-01', 100, 'INR', 1)")
    db.execute(query('upsertDayCard'), ('day', 'current', '2026-01-01'))
    db.commit()
    with db:
        for name in ('deleteTravellerEntriesForTrip', 'deleteTravellersForTrip', 'deleteCapturesForTrip', 'deleteDayCardsForTrip', 'deleteTrip'):
            db.execute(query(name), ('current',))
    for table in ('capture', 'dayCard', 'traveller', 'travellerEntry', 'trip'):
        assert db.execute('SELECT COUNT(*) FROM ' + table).fetchone()[0] == 0, table
    db.close()
print('SQLite: settings migration/round-trip, 5,000 rows, trip scope, due times, cascade and rollback/commit after hard kill passed')
