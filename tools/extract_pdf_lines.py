# Writes one row per line of the PDF: page, left, right, B(old) or -, text.
# Needs pdfplumber. Usage: python3 tools/extract_pdf_lines.py FILE.pdf > FILE.lines.tsv
import pdfplumber, re, sys
out=[]
with pdfplumber.open(sys.argv[1]) as pdf:
    for pn,page in enumerate(pdf.pages,1):
        for l in page.extract_text_lines(return_chars=True):
            bold=sum('Bold' in c['fontname'] for c in l['chars'])/len(l['chars'])
            out.append((pn, round(l['x0']), round(l['x1']), 'B' if bold>0.5 else '-', l['text']))
for r in out: print(*r, sep='\t')
