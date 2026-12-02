import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

// C2 (P7.4): the danger-state timer pulses, but its digits must stay readable at every moment of
// the pulse (design brief section 7). At the dimmest point of the animation the text colour,
// blended with the background by the animation opacity, must still reach 4.5:1.
const styles = readFileSync("src/styles.css", "utf8");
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

function dimmestOpacity() {
  const keyframes = styles.match(/@keyframes timerPulse\{([^@]*?)\}\s*\./) || styles.match(/@keyframes timerPulse\{(.*)\}/);
  const values = [...keyframes[1].matchAll(/opacity:\s*([\d.]+)/g)].map((m) => parseFloat(m[1]));
  return Math.min(...values);
}

describe("Danger timer stays readable during the pulse", () => {
  for (const mode of ["light", "dark"]) {
    it(`${mode} mode: digits at the dimmest point of the pulse reach 4.5:1`, () => {
      const block = blocks[mode];
      const ink = rgb(token(block, "--red-ink"));
      const opacity = dimmestOpacity();
      for (const name of ["--bg", "--surface", "--surface-2"]) {
        const bg = rgb(token(block, name));
        const shown = ink.map((c, i) => c * opacity + bg[i] * (1 - opacity));
        expect(contrast(shown, bg), `${mode} ${name} at opacity ${opacity}`).toBeGreaterThanOrEqual(4.5);
      }
    });
  }

  it("the pulse still exists (opacity changes during the animation)", () => {
    expect(dimmestOpacity()).toBeLessThan(1);
  });
});
