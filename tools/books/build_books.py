#!/usr/bin/env python3
"""Builds app/src/main/assets/books/books.json from tools/books/src/*.md.

    python3 tools/books/build_books.py

Each source file holds one or more books, each starting with "=== BOOK ===",
then "key: value" header lines, then "---", then the text:

    ## Chapter title          a chapter (starts a new page)
    plain line                a paragraph (lines in a block are kept, for poems)
    - item / 1. item          a list item
    [[img:name|caption]]      an illustration (assets/books/art/<name>.webp, optional)
    [^1]: text                a footnote; "[^1]" in the text becomes a small marker
    ~~text~~                  a crossed-out paragraph (still readable)

Pages are about PAGE_WORDS words, never splitting a paragraph.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "tools" / "books" / "src"
OUT = ROOT / "app" / "src" / "main" / "assets" / "books" / "books.json"
PAGE_WORDS = 170
IMAGE_WORDS = 90
GRADES = ["S", "A", "B", "C", "D"]
REQUIRED = ["id", "title", "author", "genre", "blurb",
            "piccolo.start", "piccolo.mid", "piccolo.end", "piccolo.grade",
            "piccolo.higher", "piccolo.lower", "piccolo.same"]
SUP = str.maketrans("0123456789", "⁰¹²³⁴⁵⁶⁷⁸⁹")


def marker(m):
    return m.group(1).translate(SUP)


def paragraphs(body):
    """Splits a book's text into blocks: (kind, text, extra)."""
    out = []
    for block in re.split(r"\n\s*\n", body.strip()):
        lines = [l.rstrip() for l in block.strip().split("\n") if l.strip()]
        if not lines:
            continue
        first = lines[0]
        if first.startswith("## "):
            out.append(("h", first[3:].strip(), None))
            lines = lines[1:]
            if not lines:
                continue
            first = lines[0]
        if all(re.match(r"^(- |\d+\. )", l) for l in lines):
            for l in lines:
                out.append(("li", re.sub(r"^\[\^(\d+)\]", "", l).strip(), None))
            continue
        if len(lines) == 1 and first.startswith("[[img:"):
            m = re.match(r"\[\[img:([a-z0-9_]+)\|(.*)\]\]", first)
            assert m, first
            out.append(("img", m.group(2), m.group(1)))
            continue
        if first.startswith("[^"):
            for l in lines:
                m = re.match(r"\[\^(\d+)\]:\s*(.*)", l)
                assert m, l
                out.append(("note", m.group(1).translate(SUP) + " " + m.group(2), None))
            continue
        text = "\n".join(lines)
        text = re.sub(r"\[\^(\d+)\]", marker, text)
        if text.startswith("~~") and text.endswith("~~"):
            out.append(("strike", text[2:-2], None))
        else:
            out.append(("p", text, None))
    return out


def paginate(blocks):
    pages, page, words = [], [], 0
    for kind, text, extra in blocks:
        w = IMAGE_WORDS if kind == "img" else len(text.split())
        new_chapter = kind == "h" and page
        # Footnotes stay with the paragraph they explain.
        too_long = page and kind != "note" and words + w > PAGE_WORDS and words > 40
        if new_chapter or too_long:
            pages.append(page)
            page, words = [], 0
        item = {"k": kind, "t": text}
        if extra:
            item["n"] = extra
        page.append(item)
        words += w
    if page:
        pages.append(page)
    return pages


def parse_file(path):
    books = []
    for chunk in path.read_text().split("=== BOOK ===")[1:]:
        head, _, body = chunk.partition("\n---\n")
        meta = {}
        for line in head.strip().split("\n"):
            key, _, value = line.partition(":")
            meta[key.strip()] = value.strip()
        for k in REQUIRED:
            assert meta.get(k), f"{path.name}: {meta.get('id')} is missing {k}"
        assert meta["piccolo.grade"] in GRADES, meta["id"]
        blocks = paragraphs(body)
        pages = paginate(blocks)
        words = sum(len(b[1].split()) for b in blocks)
        books.append({
            "id": meta["id"],
            "title": meta["title"],
            "subtitle": meta.get("subtitle", ""),
            "series": meta.get("series", ""),
            "volume": int(meta.get("volume", 0)),
            "of": int(meta.get("of", 0)),
            "author": meta["author"],
            "genre": meta["genre"],
            "blurb": meta["blurb"],
            "words": words,
            "images": [b[2] for b in blocks if b[0] == "img"],
            "piccolo": {k.split(".", 1)[1]: meta[k] for k in meta if k.startswith("piccolo.")},
            "pages": pages,
        })
    return books


def main():
    books = []
    for path in sorted(SRC.glob("*.md")):
        books += parse_file(path)
    ids = [b["id"] for b in books]
    assert len(ids) == len(set(ids)), "duplicate ids"
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(books, indent=1, ensure_ascii=False) + "\n")
    titles = {(b["series"] or b["title"]) for b in books}
    print(f"{len(books)} books ({len(titles)} titles), {sum(b['words'] for b in books):,} words, "
          f"{sum(len(b['pages']) for b in books)} pages, {sum(len(b['images']) for b in books)} illustrations")
    for b in books:
        print(f"  {b['id']:22s} {b['words']:5d} words {len(b['pages']):3d} pages  {b['piccolo']['grade']}")


if __name__ == "__main__":
    main()
