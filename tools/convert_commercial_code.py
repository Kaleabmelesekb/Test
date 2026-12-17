#!/usr/bin/env python3
"""Turn the supplied Commercial Code text into the app's structured data file.

Rules this script must never break:
  * No word of the source is typed, corrected, reworded or dropped here. Every
    piece of law text in the output is copied from the source file.
  * The only things removed are page furniture (the distributor's footer, the
    blank line after it and the page number) and the trailing contents list,
    which is an index of headings. The app ships the untouched source file too.
  * The only character that changes is U+0002, the PDF extractor's marker for a
    hyphen at the end of a line, which becomes "-".
  * Where a line break starts a new paragraph is a layout decision. It is made
    by the rules below plus a few listed line numbers, never by editing text.

The Kotlin test LawIntegrityTest re-checks the output against the source with
its own, separate implementation.

Usage: python3 tools/convert_commercial_code.py [--report]
"""
import hashlib
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCE = ROOT / "legal-sources" / "commercial-code-1243-2021.source.txt"
OUT_DIR = ROOT / "app" / "src" / "main" / "assets" / "laws" / "commercial-code-1243-2021"
SOURCE_SHA256 = "b2e33db3d750338308311f825c6f6fff434e753820a396faecdaf8ae4753a661"

FOOTER = "www.abyssinialaw.com"
ARTICLE_COUNT = 825
HYPHEN_MARK = "\x02"

ORDINAL = "ONE|TWO|THREE|FOUR|FIVE|SIX|SEVEN|EIGHT|NINE|TEN|ELEVEN"
STRUCT_RX = re.compile(rf"^(BOOK|TITLE|CHAPTER|SECTION)\s+({ORDINAL})$")
# Group 1 keeps the space after the number, so label + title is the printed line.
ARTICLE_RX = re.compile(r"^(Article\s*\.?\s*(\d+)(?:\s*(?:\.|-+))?\s*)(.*)$")

# Headings whose printed number is not their position in the sequence.
# {source line: (position, number as printed)}
MISPRINTED_NUMBERS = {2107: (177, 17)}
# Headings the file's own contents list cannot delimit: {position: title lines}
TITLE_LINE_COUNT = {155: 2, 189: 2, 395: 2, 538: 3, 615: 3, 620: 2, 622: 2, 639: 2, 769: 3}

# Layout only: source lines that begin a new paragraph or list item although the
# general rules would join them to the line above.
FORCED_BREAKS = {2220, 5868, 12333, 12693, 12786, 12813}
# Layout only: source lines that the rules would split but which continue a
# sentence.
FORCED_JOINS = set()

# Preamble layout, by source line number: each entry starts a new paragraph.
PREAMBLE_STARTS = {1, 4, 5, 6, 7, 11, 12, 13, 14, 16, 17, 23, 37, 43, 46, 47,
                   49, 50, 52, 59, 60, 64, 67, 72, 73, 78, 79, 83, 84, 87, 88,
                   90, 91, 92}
PREAMBLE_HEADINGS = {16, 46, 49, 59, 72, 78, 83, 87}

# Editorial notes. They are shown apart from the law and clearly labelled.
MANUAL_NOTES = {
    177: "The supplied file prints this heading as \"Article 17\". By its position "
         "between Articles 176 and 178 it is listed here as Article 177. Check the "
         "Federal Negarit Gazette before citing it.",
}


def fail(message):
    sys.exit("convert_commercial_code: " + message)


def read_source():
    data = SOURCE.read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    if digest != SOURCE_SHA256:
        fail(f"source file changed (sha256 {digest}); review it and the overrides first")
    return [line.rstrip("\r") for line in data.decode("utf-8").split("\n")]


def strip_furniture(lines, end):
    """Yield (line number, text, page label) without footers and page numbers."""
    page, i = "cover", 0
    while i < end:
        line = lines[i]
        if FOOTER in line:
            rest = line.replace(FOOTER, "")
            if rest.strip():
                yield i + 1, rest.strip(), page
            label = lines[i + 2].strip() if i + 2 < len(lines) else ""
            if re.fullmatch(r"[ivx]+|\d+", label):
                if lines[i + 1].strip():
                    fail(f"unexpected text after footer on line {i + 1}")
                page, i = label, i + 3
            else:
                i += 1
            continue
        if line.strip():
            yield i + 1, line.strip(), page
        i += 1


def join(parts):
    """Join wrapped lines of one paragraph."""
    text = ""
    for part in parts:
        if not text:
            text = part
        elif text.endswith(HYPHEN_MARK):
            text = text + part
        else:
            text = text + " " + part
    return text.replace(HYPHEN_MARK, "-")


def norm(text):
    return re.sub(r"[\W_]", "", text.replace(HYPHEN_MARK, "-").upper())


def contents_titles(lines, start):
    """Article titles from the file's trailing contents list, keyed by position."""
    text = join([t for _, t, _ in strip_furniture(lines[start:], len(lines) - start)])
    parts = re.split(
        rf"(?=\b(?:ARTICLE\s*\.?\s*\d+|(?:BOOK|TITLE|CHAPTER|SECTION) (?:{ORDINAL}))\b)", text)
    titles, previous = {}, 0
    for part in parts:
        m = re.match(r"ARTICLE\s*\.?\s*(\d+)\s*[.\-]*\s*(.*?)\s*(\d+)?\s*$", part)
        if m:
            number = int(m.group(1))
            if number == 17 and previous == 176:
                number = 177
            titles[number] = m.group(2)
            previous = number
    return titles


def article_heading(body, i, expected):
    """Return (printed label, printed number, rest of line) or None."""
    number, text, _ = body[i]
    m = ARTICLE_RX.match(text)
    if not m:
        return None
    printed = int(m.group(2))
    if number in MISPRINTED_NUMBERS:
        position, as_printed = MISPRINTED_NUMBERS[number]
        if position != expected or as_printed != printed:
            fail(f"override for line {number} no longer matches")
        return m.group(1), printed, m.group(3)
    has_stop = m.group(1).rstrip().endswith((".", "-"))
    if printed == expected and has_stop:
        return m.group(1), printed, m.group(3)
    return None


def structural_heading(body, i, expected):
    """Return (kind, label, name, next index) if a real heading starts at i."""
    m = STRUCT_RX.match(body[i][1])
    if not m:
        return None
    names, j = [], i + 1
    while j < len(body):
        text = body[j][1]
        if STRUCT_RX.match(text) or re.search(r"[a-z]", text):
            break
        names.append(text)
        j += 1
    # A real heading is followed by another heading or the next Article.
    # "SECTION SEVEN" quoted inside a sentence is not.
    if not names or j >= len(body):
        return None
    if not (STRUCT_RX.match(body[j][1]) or article_heading(body, j, expected)):
        return None
    return m.group(1), body[i][1], join(names), j


ENDS_CLAUSE = re.compile(r"([.;:,\[]|\band|\bor)\s*$")
NUMBERED = re.compile(r"^\d{1,3}\s*/")
LETTERED = re.compile(r"^(?:[a-z]|[ivx]{1,4})\)")
BRACKETED = re.compile(r"^\((?:[a-z]|[ivx]{1,4})\)")
DOTTED = re.compile(r"^\d{1,2}\.\s")
STRAY = re.compile(r"^\[+$")


def starts_paragraph(line_number, text, previous):
    if line_number in FORCED_BREAKS:
        return True
    if line_number in FORCED_JOINS:
        return False
    before = previous.replace(HYPHEN_MARK, "-")
    if previous.endswith(HYPHEN_MARK):
        return False
    if STRAY.match(text) or STRAY.match(previous):
        return True
    if NUMBERED.match(text) or LETTERED.match(text):
        return True
    if BRACKETED.match(text) or DOTTED.match(text):
        return before.endswith((":", ";"))
    return False


def parse(lines):
    toc_start = next(i for i, l in enumerate(lines) if l.strip() == "Table of Contents")
    titles = contents_titles(lines, toc_start)
    stream = list(strip_furniture(lines, toc_start))
    first = next(i for i, (_, t, _) in enumerate(stream) if t == "BOOK ONE")
    preamble_lines, body = stream[:first], stream[first:]

    preamble, buffer = [], []

    def flush_preamble():
        if buffer:
            kind = "H" if buffer[0][0] in PREAMBLE_HEADINGS else "P"
            preamble.append((kind, join([t for _, t in buffer]), buffer[0][0]))
            buffer.clear()

    for number, text, _ in preamble_lines:
        if number in PREAMBLE_STARTS:
            flush_preamble()
        buffer.append((number, text))
    flush_preamble()

    records, problems = [], []
    expected, article, paragraph = 1, None, []
    previous = ""

    def flush():
        if paragraph:
            article["paragraphs"].append(join(paragraph))
            paragraph.clear()

    i = 0
    while i < len(body):
        number, text, page = body[i]
        heading = structural_heading(body, i, expected)
        if heading:
            flush()
            article = None
            kind, label, name, i = heading
            records.append(("struct", kind, label, name, page))
            continue
        head = article_heading(body, i, expected)
        if head:
            flush()
            label, printed, rest = head
            title_lines, j = [rest], i + 1
            target = norm(titles.get(expected, ""))
            if expected in TITLE_LINE_COUNT:
                while len(title_lines) < TITLE_LINE_COUNT[expected]:
                    title_lines.append(body[j][1])
                    j += 1
            elif target:
                k, candidate = j, list(title_lines)
                while target.startswith(norm(join(candidate))) and norm(join(candidate)) != target:
                    candidate.append(body[k][1])
                    k += 1
                if norm(join(candidate)) == target:
                    title_lines, j = candidate, k
                else:
                    problems.append(("title differs from contents list", expected, number,
                                     join(title_lines), titles[expected]))
            article = {"position": expected, "label": label, "title": join(title_lines),
                       "page": page, "end_page": page, "line": number, "paragraphs": []}
            records.append(("article", article))
            expected, i, previous = expected + 1, j, ""
            continue
        if article is None:
            fail(f"text outside any Article at line {number}: {text!r}")
        if paragraph and starts_paragraph(number, text, previous):
            flush()
        elif paragraph:
            bare = previous.replace(HYPHEN_MARK, "-")
            if not ENDS_CLAUSE.search(bare) and (LETTERED.match(text) or NUMBERED.match(text)):
                problems.append(("check break", article["position"], number, previous, text))
            if bare.endswith(".") and text[0].isupper() and len(bare) < 45:
                problems.append(("possible new paragraph", article["position"], number, previous, text))
        paragraph.append(text)
        article["end_page"] = page
        previous = text
        i += 1
    flush()

    if expected - 1 != ARTICLE_COUNT:
        fail(f"found {expected - 1} Articles, expected {ARTICLE_COUNT}")
    return preamble, records, problems


def notes_for(article):
    """Editorial observations about one Article. None of them alters its text."""
    notes = []
    position = article["position"]
    if position in MANUAL_NOTES:
        notes.append(MANUAL_NOTES[position])
    paragraphs = article["paragraphs"]
    everything = " ".join(paragraphs)
    if re.search(r"\b(TITLE|CHAPTER) (,|of\b|\()", everything):
        notes.append("A Title or Chapter number is missing where the text refers to it "
                     "(\"TITLE\" or \"CHAPTER\" with nothing after it). It is missing in the "
                     "supplied file and has not been filled in.")
    if any(STRAY.match(p) for p in paragraphs):
        notes.append("The supplied file has stray \"[\" characters here. They are shown as found.")
    # "10 unsecured creditors" and "1. The following" count too: the source
    # omits or varies the stroke in those places.
    numbers = [int(m.group(1)) for p in paragraphs
               if (m := re.match(r"(\d{1,3})(?:\s*[/.]|\s+(?=[a-z]))", p))]
    if numbers and numbers != list(range(1, len(numbers) + 1)):
        notes.append("The sub-article numbers in the supplied file run "
                     + ", ".join(str(n) for n in numbers)
                     + ". They are shown as found.")
    if not paragraphs:
        notes.append("The supplied file has a heading here but no text under it.")
    elif not re.search(r"([.;:!?\"”]|\[)\s*$", paragraphs[-1]):
        notes.append("The last sentence has no closing punctuation in the supplied file. "
                     "Check the Gazette that nothing is missing.")
    return notes


def render(preamble, records):
    """One record per line, fields separated by tabs.

    D  start of the preamble          H  preamble heading     P  paragraph
    S  Book/Title/Chapter/Section: kind, printed label, name, page
    A  Article: position, printed label (with its trailing space, so that
       label + title is the printed heading), title, first page, last page, line
    N  editorial note on the current Article (not part of the law)
    """
    out = ["D\tpreamble"]
    out += [f"{kind}\t{text}" for kind, text, _ in preamble]
    for record in records:
        if record[0] == "struct":
            _, kind, label, name, page = record
            out.append(f"S\t{kind}\t{label}\t{name}\t{page}")
            continue
        a = record[1]
        out.append(f"A\t{a['position']}\t{a['label']}\t{a['title']}\t{a['page']}"
                   f"\t{a['end_page']}\t{a['line']}")
        out += [f"P\t{p}" for p in a["paragraphs"]]
        out += [f"N\t{n}" for n in notes_for(a)]
    for row in out:
        if "\n" in row or "\r" in row or HYPHEN_MARK in row:
            fail("control character left in output")
    return "\n".join(out) + "\n"


def main():
    lines = read_source()
    preamble, records, problems = parse(lines)
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / "law.tsv").write_bytes(render(preamble, records).encode("utf-8"))
    (OUT_DIR / "source.txt").write_bytes(SOURCE.read_bytes())

    articles = [r[1] for r in records if r[0] == "article"]
    noted = [a for a in articles if notes_for(a)]
    print(f"Articles {len(articles)}, headings {len(records) - len(articles)}, "
          f"preamble blocks {len(preamble)}, Articles with notes {len(noted)}")
    if "--report" in sys.argv:
        for problem in problems:
            print(problem)
        for a in noted:
            print("NOTE", a["position"], a["line"], notes_for(a))


if __name__ == "__main__":
    main()
