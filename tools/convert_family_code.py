#!/usr/bin/env python3
"""Turns the Revised Family Code PDF's lines into the app's law.tsv.

No word is typed, corrected, reworded or dropped here: every piece of law text is
copied from legal-sources/revised-family-code-213-2000.lines.tsv, which
tools/extract_pdf_lines.py reads out of the PDF. The script only decides where
headings, Articles and paragraphs begin. LawIntegrityTest compares the result
word by word with a second, independent extraction of the same PDF.
"""
import hashlib
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "legal-sources" / "revised-family-code-213-2000.lines.tsv"
SOURCE_SHA256 = "386dc0ebf445c34b0879f71d44b1cd59bda5fd44c6176941ce94b258160f20ad"
OUT = ROOT / "app" / "src" / "main" / "assets" / "laws" / "revised-family-code-213-2000" / "law.tsv"
ARTICLES = 323

ARTICLE = re.compile(r"^(Art(?:icle)?\.?\s*(?:I ?\d[\d ]*\d|\d[\d ]*\d|\d|I)[.,]*\s*[—_\-]*\s*)(.*)$")
STRUCT = re.compile(r"^(CHAPTER [A-Z]+|Sub-[Ss]ection [I\d]+\.?(?: ?-)?|[Ss]ection(?: \d+\.)?)\s*(.*)$")
ITEM = re.compile(r"^(\d{1,2} ?[)}]|\([a-z]{1,3}\)|[a-z]\))")
# Layout only: the preamble lines (by their first words) that start a paragraph.
PREAMBLE_STARTS = (
    "Federal Negarit Gazetta", "The Revised Family Code", "Addis Ababa", "PROCLAMATION", "THE REVISED",
    "Preamble", "WHEREAS", "NOW,", "1. Short", "This proclamation", "2. Effective", "Done at", "NEGASO",
    "RESIDENT", "REPUBLIC",
)


def fail(message):
    sys.exit(f"convert_family_code: {message}")


def join(parts):
    """Joins wrapped lines. A line ending in a hyphenated word joins without a space."""
    text = ""
    for part in parts:
        glue = "" if not text or re.search(r"[A-Za-z]-$", text) else " "
        text += glue + part
    return text


def read_lines():
    raw = SOURCE.read_bytes()
    if hashlib.sha256(raw).hexdigest() != SOURCE_SHA256:
        fail("the extracted lines changed; review them first")
    rows = []
    for number, row in enumerate(raw.decode("utf-8").splitlines(), 1):
        page, left, _right, weight, text = row.split("\t", 4)
        rows.append({"line": number, "page": page, "left": int(left), "bold": weight == "B",
                     "text": text.strip()})
    return rows


def is_struct(row):
    return row["text"].startswith("CHAPTER ") or bool(STRUCT.match(row["text"]))


def is_article(row):
    return row["left"] <= 64 and bool(ARTICLE.match(row["text"]))


def parse(rows):
    start = next(i for i, r in enumerate(rows) if r["text"] == "CHAPTER ONE")

    preamble = []
    for row in rows[:start]:
        heading = row["bold"]
        if not preamble or row["text"].startswith(PREAMBLE_STARTS) or preamble[-1][0] != heading:
            preamble.append([heading, [row["text"]]])
        else:
            preamble[-1][1].append(row["text"])

    records = []
    article = None
    i = start
    while i < len(rows):
        row = rows[i]
        text = row["text"]
        if is_struct(row):
            article = None
            if text.startswith("CHAPTER "):
                name = []
                while not is_struct(rows[i + 1]) and not is_article(rows[i + 1]):
                    i += 1
                    name.append(rows[i]["text"])
                records.append(("S", "CHAPTER", text, join(name), row["page"]))
            else:
                label, name = STRUCT.match(text).groups()
                kind = "SUBSECTION" if label.startswith("Sub") else "SECTION"
                # One source line carries a Section and its first Sub-Section.
                shared = re.match(r"^(.*?) (Sub-Section I\.) (.*)$", name)
                if shared:
                    records.append(("S", kind, label, shared[1], row["page"]))
                    i += 1
                    records.append(("S", "SUBSECTION", shared[2], join([shared[3], rows[i]["text"]]), row["page"]))
                else:
                    # "Section 2.Power": no space is printed, so none is added.
                    if text.startswith(label + name):
                        label, name = text, ""
                    records.append(("S", kind, label.strip(), name, row["page"]))
        elif is_article(row):
            label, title = ARTICLE.match(text).groups()
            # A long heading wraps: the next line finishes it.
            following = rows[i + 1]
            wrapped = not title.endswith((".", ",")) and (
                following["left"] >= 130 or following["text"] == "Title.")
            if wrapped:
                i += 1
                title = join([title, following["text"]])
            number = int(re.sub(r"[^0-9I]", "", re.sub(r"^Art(icle)?", "", label)).replace("I", "1"))
            position = sum(1 for r in records if r[0] == "A") + 1
            # "Article I." is the first Article: a letter I stands for the digit.
            if number != position:
                fail(f"expected Article {position}, found {text!r}")
            article = {"position": position, "label": label, "title": title, "page": row["page"],
                       "end": row["page"], "line": row["line"], "parts": []}
            records.append(("A", article))
        else:
            if article is None:
                fail(f"text outside an Article at line {row['line']}: {text!r}")
            if not article["parts"] or ITEM.match(text):
                article["parts"].append([text])
            else:
                article["parts"][-1].append(text)
            article["end"] = row["page"]
        i += 1

    found = sum(1 for r in records if r[0] == "A")
    if found != ARTICLES:
        fail(f"expected {ARTICLES} Articles, found {found}")
    return preamble, records


def numbering_gaps(paragraphs):
    """Reports "1) 2) 4)": a number the source skips or repeats."""
    numbers = [int(m[1]) for p in paragraphs if (m := re.match(r"^(\d{1,2}) ?[)}]", p))]
    letters = [m[1] for p in paragraphs if (m := re.match(r"^\(([a-hj-uw-z])\)", p))]
    for found, first, step in ((numbers, 1, lambda a: a + 1), (letters, "a", lambda a: chr(ord(a) + 1))):
        expected = first
        for value in found:
            if value != expected and value != first:
                return f"The source numbers this list irregularly ({', '.join(map(str, found))})."
            expected = step(value)
    return None


def notes_for(article, paragraphs):
    notes = []
    if not re.match(r"^Art(icle)?\.? ?%d\b" % article["position"], article["label"]):
        notes.append(f"The source prints the heading number as \"{article['label'].strip(' —_-.')}\".")
    gap = numbering_gaps(paragraphs)
    if gap:
        notes.append(gap)
    if article["position"] == 322:
        notes.append("Sub-article (2) appears to be missing words in the source.")
    return notes


def main():
    preamble, records = parse(read_lines())
    out = ["D\tpreamble"]
    out += [f"{'H' if heading else 'P'}\t{join(parts)}" for heading, parts in preamble]
    for record in records:
        if record[0] == "S":
            out.append("\t".join(record))
            continue
        a = record[1]
        paragraphs = [join(p) for p in a["parts"]]
        out.append(f"A\t{a['position']}\t{a['label']}\t{a['title']}\t{a['page']}\t{a['end']}\t{a['line']}")
        out += [f"P\t{p}" for p in paragraphs]
        out += [f"N\t{n}" for n in notes_for(a, paragraphs)]
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(("\n".join(out) + "\n").encode("utf-8"))
    print(f"{ARTICLES} Articles, {sum(r[0] == 'S' for r in records)} headings, "
          f"{sum(x.startswith('N') for x in out)} notes")


if __name__ == "__main__":
    main()
