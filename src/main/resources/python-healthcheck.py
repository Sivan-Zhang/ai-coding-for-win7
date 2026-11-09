"""Local-only import probes. No installation and no project document access."""
import ctypes
import importlib
import json
import os
import platform
import struct
import sys
import traceback

result = {"executable": sys.executable, "python": sys.version.split()[0],
          "windows": platform.platform(), "bits": struct.calcsize("P") * 8,
          "modules": {}, "loader_api": {}, "native_files": []}
if os.name == "nt":
    for name in ("AddDllDirectory", "RemoveDllDirectory", "SetDefaultDllDirectories"):
        try:
            result["loader_api"][name] = bool(getattr(ctypes.windll.kernel32, name))
        except Exception:
            result["loader_api"][name] = False

root = os.path.dirname(sys.executable)
site = os.path.join(root, "Lib", "site-packages")
for relative in ("lxml", os.path.join("numpy", ".libs")):
    directory = os.path.join(site, relative)
    if os.path.isdir(directory):
        for name in sorted(os.listdir(directory)):
            if name.lower().endswith((".dll", ".pyd")):
                file = os.path.join(directory, name)
                result["native_files"].append({"file": file, "bytes": os.path.getsize(file)})

names = ["lxml.etree", "numpy", "docx", "pptx", "openpyxl", "xlsxwriter", "pypdf", "PIL", "pandas"]
if "--quick" in sys.argv:
    names = ["lxml.etree", "numpy", "docx", "pptx", "openpyxl"]
for name in names:
    try:
        module = importlib.import_module(name)
        result["modules"][name] = {"ok": True, "file": getattr(module, "__file__", ""),
                                   "version": str(getattr(module, "__version__", ""))}
    except Exception as error:
        result["modules"][name] = {"ok": False, "error": str(error),
                                   "traceback": traceback.format_exc(limit=4)}
print(json.dumps(result, ensure_ascii=True))
