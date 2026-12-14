"""Render iPad mockup frames from main.html using Playwright."""
import asyncio
from playwright.async_api import async_playwright
import os

BASE = os.path.dirname(os.path.abspath(__file__))
HTML = os.path.join(BASE, "main.html")
OUT = BASE  # render directly into the mockups directory

FRAMES = [
    ("A-landscape", 1366, 1024, "1"),
    ("A-portrait", 1024, 1366, "1"),
    ("B-landscape", 1366, 1024, "2"),
    ("B-portrait", 1024, 1366, "2"),
    ("C-landscape", 1366, 1024, "3"),
    ("C-portrait", 1024, 1366, "3"),
]

async def main():
    async with async_playwright() as p:
        browser = await p.chromium.launch()
        for name, w, h, only in FRAMES:
            page = await browser.new_page(viewport={"width": w, "height": h})
            await page.goto(f"file://{HTML}?only={only}")
            await page.wait_for_timeout(1000)
            path = os.path.join(OUT, f"{name}.png")
            await page.screenshot(path=path, full_page=False)
            print(f"  {name}.png  ({w}x{h})")
            await page.close()
        # board
        page = await browser.new_page(viewport={"width": 1600, "height": 2000})
        await page.goto(f"file://{HTML}")
        await page.wait_for_timeout(1000)
        await page.screenshot(path=os.path.join(OUT, "board.png"), full_page=True)
        print("  board.png")
        await page.close()
        await browser.close()

asyncio.run(main())
