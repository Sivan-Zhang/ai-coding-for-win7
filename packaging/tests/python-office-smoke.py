"""Run with the packaged interpreter; creates only temporary test documents."""
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path

from docx import Document
from pptx import Presentation
from openpyxl import Workbook, load_workbook
with tempfile.TemporaryDirectory(prefix="codewise-office-") as temp:
    root = Path(temp)
    document = Document()
    document.add_paragraph().add_run("underline").underline = True
    document.save(str(root / "word.docx"))
    assert Document(str(root / "word.docx")).paragraphs[0].runs[0].underline
    slides = Presentation()
    slides.slides.add_slide(slides.slide_layouts[0])
    slides.save(str(root / "slides.pptx"))
    assert len(Presentation(str(root / "slides.pptx")).slides) == 1
    workbook = Workbook()
    workbook.active["A1"] = "ok"
    workbook.save(str(root / "book.xlsx"))
    assert load_workbook(str(root / "book.xlsx")).active["A1"].value == "ok"

fallback = r'''
import sys, tempfile, pathlib
class BrokenNative:
    def find_spec(self, name, path=None, target=None):
        if name.split('.')[0] in ('numpy', 'lxml'):
            raise OSError(127, 'simulated native DLL load failure')
sys.meta_path.insert(0, BrokenNative())
from openpyxl import Workbook, load_workbook
from openpyxl.xml import LXML
from openpyxl.compat.numbers import NUMPY
assert not LXML and not NUMPY
with tempfile.TemporaryDirectory() as temp:
    file = pathlib.Path(temp) / 'fallback.xlsx'
    workbook = Workbook(); workbook.active['A1'] = 'fallback'
    workbook.save(str(file))
    assert load_workbook(str(file)).active['A1'].value == 'fallback'
print('PASS: XLSX works with both numpy and lxml DLL loaders broken')
'''
subprocess.run([sys.executable, "-c", fallback], check=True, timeout=30)
print("PASS: Word underline / PPT / Excel roundtrip; interpreter=" + sys.executable)
