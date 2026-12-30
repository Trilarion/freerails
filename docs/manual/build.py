#!/usr/bin/env python3
"""Builds the player manual as HTML with Sphinx.

The result goes to build/client/manual/html in the root of the repository, where the distributions
take it from. An earlier result is replaced. Needs the packages in requirements.txt. The version of
the program, which the manual shows, is an optional argument; the Gradle task passes it.
"""

import importlib.util
import shutil
import subprocess
import sys
from pathlib import Path

SOURCE = Path(__file__).resolve().parent
OUTPUT = SOURCE.parents[1] / 'build' / 'client' / 'manual'


def main():
    """Builds the manual and returns the exit code."""
    missing = [name for name in ('sphinx', 'myst_parser') if importlib.util.find_spec(name) is None]
    if missing:
        print(f'Missing Python packages: {", ".join(missing)}. Install them with:\n'
              f'  "{sys.executable}" -m pip install -r "{SOURCE / "requirements.txt"}"', file=sys.stderr)
        return 1
    version = sys.argv[1] if len(sys.argv) > 1 else ''
    # Start afresh, so that no page of an earlier build is left over.
    if OUTPUT.exists():
        shutil.rmtree(OUTPUT)
    result = subprocess.run([sys.executable, '-m', 'sphinx', '-b', 'html',
                             '-D', f'version={version}', '-D', f'release={version}',
                             '-d', str(OUTPUT / 'doctrees'), str(SOURCE), str(OUTPUT / 'html')])
    if result.returncode == 0:
        print(f'Manual: {OUTPUT / "html" / "index.html"}')
    return result.returncode


if __name__ == '__main__':
    sys.exit(main())
