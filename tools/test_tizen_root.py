#!/usr/bin/env python3
"""Which of Samsung's two roots a signed package hangs from (tizen/install.py, new_tizen_root)."""
import base64
import io
import os
import sys
import zipfile

sys.path.insert(0, os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'tizen'))
from install import new_tizen_root  # noqa: E402


def package(*names):
    """A package whose author signature carries these names, in base64 broken over lines as Samsung's tool writes it."""
    f = io.BytesIO()
    with zipfile.ZipFile(f, 'w') as z:
        z.writestr('author-signature.xml', ''.join(
            '<X509Certificate>\n%s</X509Certificate>' % base64.encodebytes(b'\x30\x82' + n.encode()).decode() for n in names))
    return f


assert new_tizen_root(package('Tizen Developers CA', 'Tizen Developers Root Class'))
assert not new_tizen_root(package('Tizen Developers CA', 'Tizen Developers Root'))
print('test_tizen_root: all passed')
