"""Fail closed on privacy-sensitive declarations in the actual supplied manifest."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
a = '{http://schemas.android.com/apk/res/android}'
declarations = root.findall('uses-permission') + root.findall('uses-permission-sdk-23')
permissions = {p.get(a + 'name') for p in declarations}
scans = [p for p in declarations if p.get(a + 'name') == 'android.permission.BLUETOOTH_SCAN']
assert scans, 'BLUETOOTH_SCAN declaration missing'
for scan in scans:
    flag = scan.get(a + 'usesPermissionFlags', '')
    assert 'neverForLocation' in flag.split('|') or (flag.startswith(('0x', '0X')) and int(flag, 16) & 0x10000) or flag == '65536', 'BLUETOOTH_SCAN lost neverForLocation'
for unwanted in ('ACCESS_FINE_LOCATION', 'ACCESS_COARSE_LOCATION', 'RECORD_AUDIO', 'READ_EXTERNAL_STORAGE', 'WRITE_EXTERNAL_STORAGE'):
    assert 'android.permission.' + unwanted not in permissions, 'unexpected permission: ' + unwanted
app = root.find('application')
assert app is not None and app.get(a + 'allowBackup') == 'false', 'backup must remain disabled'
reminders = [r for r in app.findall('receiver') if r.get(a + 'name', '').endswith('ReminderReceiver')]
assert len(reminders) == 1 and reminders[0].get(a + 'exported') == 'false', 'reminder receiver must remain private'
