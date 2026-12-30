"""Read packaging metadata from the keyboard manifest for all build steps."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
ANDROID = "{http://schemas.android.com/apk/res/android}"
VERSION = ET.parse(ROOT / "AndroidManifest.xml").getroot().attrib[ANDROID + "versionName"]
NOTES = ROOT / "notes" / (VERSION + ".txt")
