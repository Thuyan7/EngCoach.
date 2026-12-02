import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

// U7 (P7.4): secondary text (footer, tagline, helper text, small labels) uses --ink-faint and must
// reach WCAG AA 4.5:1 on the page and card backgrounds, in light and dark mode.
const theme = readFileSync("src/theme.css", "utf8");
const darkStart = theme.indexOf(':root[data-theme="dark"]');
const blocks = { light: theme.slice(theme.indexOf(":root{"), darkStart), dark: theme.slice(darkStart, theme.indexOf("}", darkStart)) };

const rgb = (hex) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
const lin = (c) => ((c /= 255) <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
const luminance = ([r, g, b]) => 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b);
function contrast(a, b) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}
const token = (block, name) => (block.match(new RegExp(`${name}:\\s*(#[0-9A-Fa-f]{6})`)) || [])[1];

describe("Secondary text colour (--ink-faint) contrast", () => {
  for (const mode of ["light", "dark"]) {
    for (const background of ["--bg", "--surface", "--surface-2"]) {
      it(`${mode} mode on ${background} reaches 4.5:1`, () => {
        const block = blocks[mode];
        expect(contrast(rgb(token(block, "--ink-faint")), rgb(token(block, background)))).toBeGreaterThanOrEqual(4.5);
      });
    }
  }

  it("stays lighter than the soft text colour so the hierarchy is kept (light mode)", () => {
    const soft = luminance(rgb(token(blocks.light, "--ink-soft")));
    const faint = luminance(rgb(token(blocks.light, "--ink-faint")));
    expect(faint).toBeGreaterThan(soft);
  });
});
