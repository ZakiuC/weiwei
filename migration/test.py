import json
import os
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parent.parent
DEPS = ROOT / 'tools/migration'
BUILD = Path(json.loads((ROOT / 'output/build-result.json').read_text())['build_directory'])
JAVA_HOME = Path(os.environ.get('JAVA_HOME', '/usr/lib/jvm/java-17-openjdk-amd64'))
ANDROID_JAR = Path(os.environ.get('ANDROID_JAR', '/home/zakiu/Android/Sdk/platforms/android-34/android.jar'))
if not ANDROID_JAR.is_file():
    ANDROID_JAR = DEPS / 'android.jar'
TESTS = BUILD / 'tests'
TESTS.mkdir(exist_ok=True)
PROGRAM = BUILD / 'classes'
BASE = [str(TESTS), str(PROGRAM), str(ANDROID_JAR), str(DEPS / 'service/classes.jar'),
        str(DEPS / 'interface/classes.jar')]
WITH_API = BASE + [str(DEPS / 'api/classes.jar')]
sources = sorted((ROOT / 'migration/tests').rglob('*.java'))
subprocess.run([str(JAVA_HOME / 'bin/javac'), '-encoding', 'UTF-8', '-cp', os.pathsep.join(WITH_API),
                '-d', str(TESTS), *map(str, sources)], check=True)
for name, classpath in [('FakeLocationTest', WITH_API), ('AppIsolationTest', BASE)]:
    subprocess.run([str(JAVA_HOME / 'bin/java'), '-ea', '-cp', os.pathsep.join(classpath), name], check=True)
