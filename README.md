# Hig · ሕግ

An offline Android reader for Ethiopian law. It starts with the Commercial Code,
Proclamation No. 1243/2021 (825 Articles).

**This is an unofficial copy.** Check the Federal Negarit Gazette before relying on it.
The Amharic version prevails over the English one (Proclamation No. 3/1995, Art. 2(4)).

## Features

- Contents tree by Book, Title, Chapter and Section; jump to any Article number
- Full-text and phrase search, with a filter by Book
- Tappable cross-references between Articles
- Bookmarks, coloured highlights, notes, history, reading progress and export
- Read-aloud, five themes, adjustable text
- Heading quiz, flashcards and an Article of the day
- Share and copy with a citation
- The source file, page by page, to check any Article against
- No internet permission

## The legal text

`legal-sources/` holds the supplied file, byte for byte. `tools/convert_commercial_code.py`
turns it into `app/src/main/assets/laws/`. Never edit the generated files by hand.

The converter removes page footers and page numbers, joins wrapped lines and replaces
the file's line-end hyphen mark with `-`. It leaves wording, spelling and punctuation
as found. The tests compare every word, in order, and CI fails if the bundled text no
longer matches the source.

### Known problems in the source file

These are shown in the app as notes and are **not corrected**:

- Article 177 is printed as "Article 17."
- Some Title and Chapter numbers are blank (Articles 703, 705, 707)
- Stray "[" lines and some missing closing punctuation

The checks cover the supplied text extraction only. It has not been proofread against
the Gazette or the PDF page images.

## Adding another law

1. Put the source file in `legal-sources/`.
2. Write a converter for it in `tools/` (each source is laid out differently) that
   produces `law.tsv` and `source.txt` in `app/src/main/assets/laws/<id>/`.
3. Add a line to `app/src/main/assets/laws/catalog.tsv`.
4. Add integrity tests like `LawIntegrityTest`.

## Building

```
./gradlew :core:test :app:assembleDebug
```

Needs JDK 17 and Android SDK 36. GitHub Actions runs the text check, tests, lint, the
build and an emulator test, and keeps the APK and screenshots as downloads.

The CI APK is signed with a temporary debug key. A newer build may refuse to install
over an older one, and uninstalling deletes your notes, so export them first. A proper
release key is still to be set up; do not commit it to this repository.
