import { $, $$, browser, driver } from "@wdio/globals";

export type Element = ReturnType<typeof $>;
export type Elements = ReturnType<typeof $$>;

const DEFAULT_TIMEOUT_MS = 20_000;
const TYPE_ATTEMPTS = 3;
const TYPE_SETTLE_MS = 3_000;
const REVEAL_SWIPES = 5;
const REVEAL_PERCENT = 0.6;
/**
 * Half the `RatingSlider` thumb slot (24 dp): the Material3 slider insets its first and last stop by half the thumb
 * width from the node edges, so stop n sits at `left + inset + (width - 2 * inset) * (n - 1) / 9`.
 */
const RATING_SLIDER_INSET_DP = 12;
const RATING_MIN = 1;
const RATING_MAX = 10;
const ANDROID_BASE_DPI = 160;

/** Shared locator and interaction helpers. Selector strings live only in Page Objects and support code. */
export abstract class BasePage {
  /** Element whose Compose test tag (exposed as resource id) is exactly `tag`. */
  protected byTag(tag: string): Element {
    return $(`android=new UiSelector().resourceId("${tag}")`);
  }

  /** Elements whose resource id matches the regex source `pattern`. */
  protected byTagPattern(pattern: string): Elements {
    return $$(`android=new UiSelector().resourceIdMatches("${pattern}")`);
  }

  protected async waitForVisible(element: Element, timeout = DEFAULT_TIMEOUT_MS): Promise<void> {
    await element.waitForDisplayed({ timeout });
  }

  /**
   * Scrolls the screen's scrollable container until `locate()` is on screen. Small screens (the CI emulator is
   * 320x640) leave lower fields off screen, and Compose only exposes on-screen nodes, so waiting alone times out.
   * Tries downwards first, then upwards; does nothing when the element is already shown or nothing scrolls.
   *
   * `mobile: scrollGesture` answers `false` after every swipe on the Compose forms, even when the content moved
   * and more is left below (every call in CI runs 51083912535 and 51088039054). Trusting it alone stopped after one
   * swipe each way, so a control more than one swipe below the top was never reached: the slice-9 "Status" row
   * pushed the movie Save that far down (movieLookup, job 157750355189). A direction ends when the gesture reports
   * no more scrolling and the screen did not change.
   */
  protected async reveal(locate: () => Element): Promise<void> {
    if (await locate().isDisplayed()) return;
    // The soft keyboard covers the lower half of the container, so a swipe there would reach the keyboard
    // window instead of the form (SP4, run 45177627167). Close it before scrolling.
    await this.hideKeyboard();
    if (await locate().isDisplayed()) return;
    const container = $("android=new UiSelector().scrollable(true)");
    if (!(await container.isExisting())) return;
    let screen = await browser.getPageSource();
    for (const direction of ["down", "up"] as const) {
      for (let swipe = 0; swipe < REVEAL_SWIPES; swipe++) {
        const canScrollMore = await browser.execute("mobile: scrollGesture", {
          elementId: await container.elementId,
          direction,
          percent: REVEAL_PERCENT,
        });
        if (await locate().isDisplayed()) return;
        const previous = screen;
        screen = await browser.getPageSource();
        if (!canScrollMore && screen === previous) break;
      }
    }
  }

  /**
   * Sets a rating with one coordinate tap on the single slider node, at the stop for `value` computed from the
   * node bounds (design D10). The readout is hidden from accessibility, so the tap is checked by the "Clear"
   * action appearing; the exact value is pinned by the list badge ("Rating n of 10") after saving.
   */
  protected async tapRatingStop(slider: () => Element, clear: () => Element, value: number): Promise<void> {
    if (!Number.isInteger(value) || value < RATING_MIN || value > RATING_MAX) {
      throw new Error(`Rating ${value} is not an integer from ${RATING_MIN} to ${RATING_MAX}`);
    }
    await this.hideKeyboard();
    await this.reveal(slider);
    const dpi = Number(await driver.getDisplayDensity());
    const inset = (RATING_SLIDER_INSET_DP * dpi) / ANDROID_BASE_DPI;
    const { x, y } = await slider().getLocation();
    const { width, height } = await slider().getSize();
    const fraction = (value - RATING_MIN) / (RATING_MAX - RATING_MIN);
    await driver.execute("mobile: clickGesture", {
      x: Math.round(x + inset + (width - 2 * inset) * fraction),
      y: Math.round(y + height / 2),
    });
    await this.reveal(clear);
    await this.waitForVisible(clear());
  }

  /**
   * Whether a single-choice option is the chosen one. Compose reports `selected` as the Android selected state
   * only for the tab role (tabs, bottom bar items); other selectable options, such as the radio-button role of a
   * segmented button, are reported as checkable and checked instead.
   */
  protected async isChosen(element: Element): Promise<boolean> {
    if (!(await element.isExisting())) return false;
    return (await element.isSelected()) || (await element.getAttribute("checked")) === "true";
  }

  protected async hideKeyboard(): Promise<void> {
    if (await browser.isKeyboardShown()) await browser.hideKeyboard();
  }

  protected async tap(element: Element, timeout = DEFAULT_TIMEOUT_MS): Promise<void> {
    await this.reveal(() => element);
    await element.waitForDisplayed({ timeout });
    await element.waitForEnabled({ timeout });
    await element.click();
  }

  /**
   * Replaces the content of a text field with `text`. Compose fields sometimes keep the previous text when
   * cleared through the accessibility API (the new text was appended), and an element handle keeps reporting
   * the old text, so the field is looked up again for every check and the replacement is retried.
   * Every attempt reveals the field again, before and after the click: the click can open the soft keyboard,
   * which pushes the field off screen, and Compose only exposes on-screen nodes (#98). A field lost mid-attempt
   * counts as a failed attempt, not as a test failure.
   */
  protected async typeText(locate: () => Element, text: string, timeout = DEFAULT_TIMEOUT_MS): Promise<void> {
    let lastError: unknown;
    for (let attempt = 1; attempt <= TYPE_ATTEMPTS; attempt++) {
      try {
        await this.revealDisplayed(locate, timeout);
        await locate().click();
        await this.revealDisplayed(locate, timeout);
        await locate().clearValue();
        await locate().setValue(text);
      } catch (error) {
        lastError = error;
        continue;
      }
      const typed = await browser
        .waitUntil(async () => (await locate().getText()) === text, { timeout: TYPE_SETTLE_MS, interval: 250 })
        .catch(() => false);
      if (typed) return;
    }
    throw new Error(`The field did not end up with the typed text after ${TYPE_ATTEMPTS} attempts`, {
      cause: lastError,
    });
  }

  private async revealDisplayed(locate: () => Element, timeout: number): Promise<void> {
    await this.reveal(locate);
    await locate().waitForDisplayed({ timeout });
  }
}
