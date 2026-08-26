#!/usr/bin/env python3
"""Count project-level libraries that IntelliJ imported without class roots.

Reads the model IntelliJ writes for an external build system, not anything
Gradle produces. Close the project window first: the model is flushed on close.

    ./tools/count-empty-roots.py [directory]

Defaults to the current directory. The model is matched by the module paths it
references, so it is found whether the directory was opened as its own project
or as part of an enclosing one.
"""
import os
import sys
import glob
import xml.etree.ElementTree as ET

target = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.getcwd())
needle = os.sep + os.path.basename(target) + os.sep

caches = [
    os.path.expanduser("~/Library/Caches/JetBrains"),  # macOS
    os.path.expanduser("~/.cache/JetBrains"),          # Linux
    os.path.expandvars(r"%LOCALAPPDATA%\JetBrains"),   # Windows
]

models = []
for cache in caches:
    models += glob.glob(os.path.join(
        cache, "*", "projects", "*", "external_build_system"))


def references(model, fragment):
    """Does this imported model contain modules from `fragment`?"""
    for module in glob.glob(os.path.join(model, "modules", "*.xml")):
        with open(module, encoding="utf-8", errors="replace") as f:
            if fragment in f.read():
                return True
    return False


def count(model):
    path = os.path.join(model, "project", "libraries.xml")
    if not os.path.exists(path):
        return None
    total, empty = 0, []
    for library in ET.parse(path).getroot().iter("library"):
        classes = library.find("CLASSES")
        if classes is None:
            continue
        total += 1
        if classes.find("root") is None:
            empty.append(library.get("name"))
    return path, total, empty


matches = [m for m in models if references(m, needle)]

if not matches:
    print(f"No imported model references '{os.path.basename(target)}'.")
    print("Open it in IntelliJ, let the Gradle import finish, close the")
    print("window, then run this again.")
    imported = [m for m in models if count(m)]
    if imported:
        print("\nModels that do exist:")
        for m in sorted(imported):
            print(f"  {os.path.basename(os.path.dirname(m))}")
    sys.exit(1)

for model in sorted(matches, key=os.path.getmtime):
    result = count(model)
    if result is None:
        print(f"{model}\n  opened, but no Gradle import has completed yet\n")
        continue
    path, total, empty = result
    print(path)
    print(f"  {len(empty)} of {total} libraries have no class roots")
    for name in sorted(empty):
        print(f"    {name}")
    print()
