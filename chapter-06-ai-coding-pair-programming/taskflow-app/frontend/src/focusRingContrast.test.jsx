import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

// C1 (P7.4): the focus indicator must reach 3:1 against the page background (WCAG 2.4.11 / 1.4.11).
// The ring is a solid colour (no alpha) so its contrast does not depend on what is behind it.
const css = readFileSync("src/theme.css", "utf8");
const darkStart = css.indexOf(':root[data-theme="dark"]');
const blocks = {
  light: css.slice(css.indexOf(":root{"), darkStart),
  dark: css.slice(darkStart, css.indexOf("}", darkStart)),
};

function luminance(hex) {
  const [r, g, b] = [1, 3, 5]
    .map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}
function contrast(a, b) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}
function token(block, name) {
  const match = block.match(new RegExp(`${name}:\\s*([^;]+);`));
  return match ? match[1].trim() : "";
}
function ringColour(focusValue) {
  const hexes = focusValue.match(/#[0-9A-Fa-f]{6}/g);
  return hexes ? hexes[hexes.length - 1] : null;
}

describe("Focus ring contrast", () => {
  for (const mode of ["light", "dark"]) {
    it(`${mode} mode: the ring is a solid colour with at least 3:1 against the page and card backgrounds`, () => {
      const block = blocks[mode];
      const ring = ringColour(token(block, "--focus"));
      expect(ring).not.toBeNull();
      expect(contrast(ring, token(block, "--bg"))).toBeGreaterThanOrEqual(3);
      expect(contrast(ring, token(block, "--surface"))).toBeGreaterThanOrEqual(3);
    });
  }

  it("the ring keeps a gap in the surface colour so it also separates from filled buttons", () => {
    expect(token(blocks.light, "--focus")).toContain("var(--surface)");
    expect(token(blocks.dark, "--focus")).toContain("var(--surface)");
  });
});
