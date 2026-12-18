#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""Frames every store screenshot with its caption, in English and Italian.

    python3 tools/store/frame_all.py

Reads docs/release/screenshots/raw/{tall,square}/ (made by tools/store/shoot.sh) and writes
docs/release/screenshots/{en,it}/. The captions are listed in docs/release/store-listing.md too.
"""
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RAW = os.path.join(ROOT, "docs", "release", "screenshots", "raw")
# out name, raw screen, square?, English caption, Italian caption
SHOTS = [
    ("01-home", "tall/01-home.png", False,
     "Pages of apps, with unread counts", "Pagine di app, con i non letti"),
    ("02-active-frames", "tall/02-frames.png", False,
     "Active Frames: every open app at a glance", "Active Frames: le app aperte a colpo d'occhio"),
    ("03-hub", "tall/03-hub.png", False,
     "The Hub: all your messages in one list", "L'Hub: tutti i messaggi in un'unica lista"),
    ("04-reply", "tall/04-conversation.png", False,
     "Reply without opening the app", "Rispondi senza aprire l'app"),
    ("05-search", "tall/05-search.png", False,
     "Type to search, or to act", "Scrivi per cercare, o per agire"),
    ("06-folders", "tall/06-folder.png", False,
     "Folders and a grid of your choice", "Cartelle e una griglia a tua scelta"),
    ("07-dark", "tall/07-hub-accounts-dark.png", False,
     "Light or dark, with every account at hand", "Chiaro o scuro, con gli account a portata di mano"),
    ("08-square", "square/01-home.png", True,
     "Made for square screens and keyboards too", "Pensato anche per schermi quadrati e tastiere"),
]

for lang, index in (("en", 3), ("it", 4)):
    out = os.path.join(ROOT, "docs", "release", "screenshots", lang)
    os.makedirs(out, exist_ok=True)
    for shot in SHOTS:
        cmd = [sys.executable, os.path.join(ROOT, "tools", "store", "frame.py"),
               os.path.join(RAW, shot[1]), os.path.join(out, shot[0] + ".png"), shot[index]]
        if shot[2]:
            cmd.append("--square")
        subprocess.run(cmd, check=True)
print("done")
