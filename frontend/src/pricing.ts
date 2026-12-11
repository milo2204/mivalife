import type { BookedDate } from "./types";

/** 16 -> "$16.00" */
export function money(amount: number): string {
  return amount.toLocaleString("en-US", { style: "currency", currency: "USD" });
}

/** "$16.00 · 4-class rate", "Free · first class", "Price to be confirmed" */
export function priceText(d: BookedDate): string {
  if (d.rate === "FREE_FIRST_CLASS") return "Free · first class";
  if (d.price === null) return "Price to be confirmed";
  return d.rate === "FOUR_CLASS_RATE" ? `${money(d.price)} · 4-class rate` : money(d.price);
}

/** "$48.00", or a note when a class has no price set yet */
export function totalText(total: number | null): string {
  return total === null ? "To be confirmed at the studio" : money(total);
}

/** Sum of the prices; null when any is unknown. */
export function sumOf(dates: BookedDate[]): number | null {
  let sum = 0;
  for (const d of dates) {
    if (d.price === null) return null;
    sum += d.price;
  }
  return Math.round(sum * 100) / 100;
}

/** A class and its 4-class bundles. */
export interface ClassCosts {
  className: string;
  /** full groups of 4 dates of this class (none when fewer than 4 were picked) */
  bundles: { number: number; dates: BookedDate[]; subtotal: number | null }[];
}

/** Groups priced dates by class (in order of each class's first date), then by bundle. */
export function groupCosts(dates: BookedDate[]): ClassCosts[] {
  const byClass = new Map<string, BookedDate[]>();
  for (const d of dates) {
    byClass.set(d.className, [...(byClass.get(d.className) ?? []), d]);
  }
  return [...byClass].map(([className, classDates]) => {
    const bundleNumbers = [...new Set(classDates.flatMap((d) => (d.bundle === null ? [] : [d.bundle])))];
    return {
      className,
      bundles: bundleNumbers.map((number) => {
        const inBundle = classDates.filter((d) => d.bundle === number);
        return { number, dates: inBundle, subtotal: sumOf(inBundle) };
      }),
    };
  });
}
