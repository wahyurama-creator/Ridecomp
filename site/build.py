#!/usr/bin/env python3
"""Puts the landing page together: python3 site/build.py <folder of the gh-pages checkout>"""
import base64
import json
import pathlib
import sys

import roadmap

src = pathlib.Path(__file__).parent
read = lambda *names: "".join((src / name).read_text() for name in names)
legend, road = roadmap.build(src.parent / "docs", json.loads(read("roadmap.json")))
page = read("page.html")
pages = {
    "index.html": (page, {
        "{{geo}}": read("kaliurang.json"),
        "{{pano}}": base64.b64encode((src / "merapi.webp").read_bytes()).decode(),
        "{{phonecss}}": read("phone.css"),
        "{{js}}": read("app.js", "map.js", "phone.js", "start.js") + "function start3d(){\n" + read("bike.js", "scene.js") + "}\n" + read("roadmap.js", "stand.js"),
        "{{legend}}": legend,
        "{{road}}": road,
    }),
    # the guide shares the colours, letters and top bar: everything in the styles before the opening
    "pasang/index.html": (read("install.html"), {
        "{{base}}": page.split("<style>")[1].split("/* opening")[0].replace("url(archivo", "url(../archivo"),
        "{{js}}": read("app.js", "install.js"),
    }),
}
for name, (text, parts) in pages.items():
    for mark, part in parts.items():
        if text.count(mark) != 1:
            sys.exit(f"{name}: {mark} must be there exactly once")
        text = text.replace(mark, part)
    target = pathlib.Path(sys.argv[1]) / name
    target.parent.mkdir(exist_ok=True)
    target.write_text(text)
