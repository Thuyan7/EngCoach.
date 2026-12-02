import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

// U2 (P7.4): a keyboard user must see where the focus is on every control (brief section 7).
// theme.css draws the ring with box-shadow on :focus-visible; later component rules that set
// "box-shadow:none" must not hide it.
function loadStyles() {
  const style = document.createElement("style");
  style.textContent = readFileSync("src/styles.css", "utf8") + "\n" + readFileSync("src/theme.css", "utf8");
  document.head.appendChild(style);
}

function focusedShadow(html) {
  document.body.innerHTML = html;
  const element = document.body.firstElementChild;
  element.focus();
  return { focused: document.activeElement === element, shadow: getComputedStyle(element).boxShadow };
}

describe("Focus ring is not hidden by component rules", () => {
  loadStyles();
  const controls = {
    "Log out button": '<button class="header-signout">Log out</button>',
    "theme toggle": '<button class="theme-toggle">T</button>',
    "question navigator button": '<button class="q-dot">2</button>',
    "answered question navigator button": '<button class="q-dot" data-answered="true">2</button>',
    "current question navigator button": '<button class="q-dot" aria-current="step">1</button>',
    "primary button": '<button class="btn btn-primary">Next</button>',
    "secondary button": '<button class="btn btn-secondary">Previous</button>',
  };

  for (const [name, html] of Object.entries(controls)) {
    it(`${name} shows a visible ring when focused`, () => {
      const result = focusedShadow(html);
      expect(result.focused).toBe(true);
      expect(result.shadow).toContain("var(--focus)");
    });
  }
});
