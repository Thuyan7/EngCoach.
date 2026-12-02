import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

// U4 (P7.4): white text on a solid primary fill must reach WCAG AA (4.5:1). The brand green stays
// (owner decision: green palette kept), so solid fills that carry white text use a darker token.
const css = readFileSync("src/styles.css", "utf8") + "\n" + readFileSync("src/theme.css", "utf8");

function luminance(hex) {
  const channels = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255);
  const [r, g, b] = channels.map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}
function contrast(a, b) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}
function lightToken(name) {
  const root = css.slice(css.indexOf(":root{"), css.indexOf(':root[data-theme="dark"]'));
  const match = root.match(new RegExp(`${name}:\\s*(#[0-9A-Fa-f]{6})`));
  return match ? match[1] : null;
}

function backgroundOf(html) {
  const style = document.createElement("style");
  style.textContent = css;
  document.head.appendChild(style);
  document.body.innerHTML = html;
  return getComputedStyle(document.body.firstElementChild).background || getComputedStyle(document.body.firstElementChild).backgroundColor;
}

describe("White text on solid primary fills (WCAG AA)", () => {
  it("the solid token exists and reaches 4.5:1 with white in light mode", () => {
    const solid = lightToken("--primary-solid");
    expect(solid).not.toBeNull();
    expect(contrast("#FFFFFF", solid)).toBeGreaterThanOrEqual(4.5);
  });

  const fills = {
    "primary button": '<button class="btn btn-primary">Next</button>',
    "green button": '<button class="btn btn-green">Start</button>',
    "active filter chip": '<button class="chip-active">Part 5</button>',
    "active vocabulary filter": '<button class="vocab-filter is-active">All</button>',
    "current question number": '<button class="q-dot" aria-current="step">1</button>',
    "audio play button": '<button class="audio-play">Play</button>',
  };
  for (const [name, html] of Object.entries(fills)) {
    it(`${name} uses the solid token as its fill`, () => {
      expect(backgroundOf(html)).toContain("var(--primary-solid)");
    });
  }
});
