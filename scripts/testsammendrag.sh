#!/usr/bin/env bash
# Kjører testene og skriver ut antall tester og hver feil, lest fra JUnit-XML.
# Argumenter sendes videre til `./gradlew test`, for eksempel: --tests '*ROAHVilkårControllerTest'
# Med --tests feiler RunCucumberTest alltid med initializationError. Den tas ikke med i sammendraget.
set -uo pipefail
cd "$(dirname "$0")/.."

rm -rf build/test-results/test
./gradlew test -q "$@" 2>&1 | grep -E "^e:" || true

python3 - <<'EOF'
import glob, sys, xml.etree.ElementTree as E
antall, feil = 0, 0
for f in glob.glob('build/test-results/test/*.xml'):
    r = E.parse(f).getroot()
    antall += int(r.get('tests'))
    for tc in r.iter('testcase'):
        if tc.get('classname', '').endswith('RunCucumberTest') and tc.get('name') == 'initializationError':
            continue
        for x in tc.findall('failure') + tc.findall('error'):
            feil += 1
            print(f"FEIL {tc.get('classname')} {tc.get('name')} :: {x.get('message', '')[:300]}")
print(f"tester {antall}, feil {feil}")
sys.exit(1 if feil or antall == 0 else 0)
EOF
