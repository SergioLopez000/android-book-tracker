import { BasePage, type Element } from "./base.page.ts";
import { type SectionName, sectionNavTags } from "./tags.ts";

/** Bottom navigation bar (Books, Movies, Lists). */
class SectionNavPage extends BasePage {
  private item(section: SectionName): Element {
    return this.byTag(sectionNavTags[section]);
  }

  /** Taps the bar item of `section`. The bar is outside the scrolling list, so nothing needs revealing. */
  async select(section: SectionName): Promise<void> {
    await this.tap(this.item(section));
  }

  /** The item of `section` is the selected tab. */
  async assertSelected(section: SectionName): Promise<void> {
    await this.waitForVisible(this.item(section));
    await this.item(section).waitUntil(async () => this.item(section).isSelected(), {
      timeoutMsg: `The ${section} tab did not become selected`,
    });
  }
}

export const sectionNav = new SectionNavPage();
