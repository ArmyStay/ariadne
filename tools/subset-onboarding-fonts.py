#!/usr/bin/env python3
"""Offline font preparation: fonttools required. Input = upstream Google Fonts TTF/OFL directory.
Downloads are never performed by the app. See docs/ONBOARDING.md for provenance.
"""
from pathlib import Path
import hashlib, json, sys
from fontTools.ttLib import TTFont
from fontTools import subset
from fontTools.varLib.instancer import instantiateVariableFont
root = Path(__file__).resolve().parents[1]
source = Path(sys.argv[1])
output = root / 'core/design/src/commonMain/composeResources/font'
licenses = root / 'core/design/src/commonMain/composeResources/files/onboarding-fonts'
licenses.mkdir(parents=True, exist_ok=True)
text = (root / 'ui/app/src/commonMain/kotlin/com/ariadne/app/OnboardingCopy.kt').read_text() + (root / 'ui/app/src/commonMain/kotlin/com/ariadne/app/OnboardingPreferences.kt').read_text()
text += ''.join(chr(i) for i in range(32,127)) + '✓€₹£¥₩د.إ·—…'
manifest=[]
for name, suffix in [('notosanstamil','tamil'),('notosansdevanagari','devanagari'),('notosansarabic','arabic'),('notosansjp','japanese'),('notosanskr','korean'),('notosanssc','chinese')]:
    path = source / (name + '.ttf')
    font = TTFont(path)
    axes = {axis.axisTag: 400 if axis.axisTag == 'wght' else axis.defaultValue for axis in font['fvar'].axes}
    font = instantiateVariableFont(font, axes, inplace=True)
    options = subset.Options()
    options.layout_features = ['*'] # keep shaping/ligatures, especially Arabic and Indic scripts
    options.name_IDs = ['*']
    sub = subset.Subsetter(options=options); sub.populate(text=text); sub.subset(font)
    family = 'Ariadne Setup ' + suffix.title()
    for record in font['name'].names:
        value = {1:family,2:'Regular',3:family+' Regular',4:family+' Regular',6:family.replace(' ','')+'-Regular',16:family,17:'Regular'}.get(record.nameID)
        if value: record.string=value.encode(record.getEncoding(), errors='replace')
    dest = output / ('onboarding_' + suffix + '.ttf')
    font.save(dest)
    (licenses / (name + '-OFL.txt')).write_bytes((source / (name + '-OFL.txt')).read_bytes())
    manifest.append({'family':name,'source':'https://github.com/google/fonts/tree/main/ofl/'+name,
                     'upstreamSha256':hashlib.sha256(path.read_bytes()).hexdigest(),
                     'asset':dest.name,'sha256':hashlib.sha256(dest.read_bytes()).hexdigest(),'bytes':dest.stat().st_size})
(licenses / 'provenance.json').write_text(json.dumps(manifest,indent=2)+'\n')
print('Bundled subset bytes:',sum(row['bytes'] for row in manifest))
