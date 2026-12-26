#!/usr/bin/env python3
"""Checks that every relative link in the project's Markdown files leads to an existing file and heading."""

import re
import sys
import unicodedata
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parent.parent
SKIPPED_FOLDERS = {".git", ".gradle", ".kotlin", ".codex", "build", "node_modules"}
LINK = re.compile(r"\[[^\]]*\]\(<?([^)\s>]+)>?(?:\s+\"[^\"]*\")?\)|<(?:img|a)\s[^>]*?(?:src|href)=\"([^\"]+)\"")
HEADING = re.compile(r"^#{1,6}\s+(.+?)\s*#*$")


def anchors(path):
    """Heading ids as GitHub creates them."""
    found, seen, fenced = set(), {}, False
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.lstrip().startswith("```"):
            fenced = not fenced
        match = None if fenced else HEADING.match(line)
        if not match:
            continue
        text = re.sub(r"\[([^\]]*)\]\([^)]*\)", r"\1", match.group(1)).lower()
        kept = (c for c in text if c in " -_" or unicodedata.category(c)[0] in "LN")
        name = "".join(kept).replace(" ", "-")
        count = seen.get(name, 0)
        seen[name] = count + 1
        found.add(f"{name}-{count}" if count else name)
    return found


def links(path):
    text = re.sub(r"```.*?```", "", path.read_text(encoding="utf-8"), flags=re.DOTALL)
    text = re.sub(r"`[^`\n]*`", "", text)
    return [first or second for first, second in LINK.findall(text)]


def problems(path):
    for link in links(path):
        if re.match(r"[a-z][a-z0-9+.-]*:", link, re.IGNORECASE):
            continue
        target, _, heading = unquote(link).partition("#")
        file = (path.parent / target).resolve() if target else path
        if not file.exists():
            yield f"{path.relative_to(ROOT)}: {link} does not exist"
        elif heading and file.suffix == ".md" and heading not in anchors(file):
            yield f"{path.relative_to(ROOT)}: {link} has no such heading"


def main():
    files = [
        path for path in sorted(ROOT.rglob("*.md"))
        if not SKIPPED_FOLDERS.intersection(path.relative_to(ROOT).parts)
    ]
    found = [problem for path in files for problem in problems(path)]
    print("\n".join(found) if found else f"All links in {len(files)} Markdown files work.")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
