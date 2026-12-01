import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

// U1 (P7.4): the app loads styles.css first and theme.css second. The timer state rules in
// styles.css must not be overridden by the base timer rules in theme.css, otherwise the timer
// stays in the primary colour at under 5 minutes and under 1 minute (design brief section 3).
function loadStyles() {
  const style = document.createElement("style");
  style.textContent = readFileSync("src/styles.css", "utf8") + "\n" + readFileSync("src/theme.css", "utf8");
  document.head.appendChild(style);
}

function timer(stateClass) {
  document.body.innerHTML = `
    <svg><circle class="timer-ring-value ${stateClass ? `timer-ring-value--${stateClass}` : ""}"></circle></svg>
    <span class="timer-digits ${stateClass ? `timer-digits--${stateClass}` : ""}">00:59</span>`;
  return {
    ring: getComputedStyle(document.querySelector("circle")).stroke,
    digits: getComputedStyle(document.querySelector(".timer-digits")).color,
  };
}

describe("Timer colour states (design brief section 3)", () => {
  loadStyles();

  it("normal state keeps the primary colour", () => {
    const t = timer("");
    expect(t.digits).toBe("var(--primary-ink)");
    expect(t.ring).toBe("var(--primary)");
  });

  it("warning state (under 5 minutes) uses the warning colour for digits and ring", () => {
    const t = timer("warning");
    expect(t.digits).toBe("var(--warning)");
    expect(t.ring).toBe("var(--warning)");
  });

  it("danger state (under 1 minute) uses the danger colour for digits and ring", () => {
    const t = timer("danger");
    expect(t.digits).toBe("var(--danger)");
    expect(t.ring).toBe("var(--danger)");
  });
});
