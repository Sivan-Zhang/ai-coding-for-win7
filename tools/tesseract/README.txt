Local OCR runtime location

Place a Windows-compatible Tesseract distribution in this directory:

  tools\tesseract\tesseract.exe
  tools\tesseract\tessdata\chi_sim.traineddata
  tools\tesseract\tessdata\eng.traineddata

The client also detects tesseract.exe from the system PATH.

Optional overrides:

  AI_CODING_OCR_TESSERACT=C:\path\to\tesseract.exe
  AI_CODING_OCR_LANGUAGES=chi_sim+eng

OCR runs locally. Image pixels are not sent to the text-only model; only the
recognized text, image dimensions, file name, and size become text context.
