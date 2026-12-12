import type { BookedDate } from "./types";

/** 16 -> "$16.00" */
export function money(amount: number): string {
  return amount.toLocaleString("en-US", { style: "currency", currency: "USD" });
}

/** The words around prices; the main page passes its Spanish ones (i18n.tsx, price). */
export interface PriceWords {
  free: string;
  toConfirm: string;
  fourRate: (amount: string) => string;
  totalToConfirm: string;
}

const ENGLISH: PriceWords = {
  free: "Free · first class",
  toConfirm: "Price to be confirmed",
  fourRate: (amount) => `${amount} · 4-class rate`,
  totalToConfirm: "To be confirmed at the studio",
};

/** "$16.00 · 4-class rate", "Free · first class", "Price to be confirmed" */
export function priceText(d: BookedDate, words: PriceWords = ENGLISH): string {
  if (d.rate === "FREE_FIRST_CLASS") return words.free;
  if (d.price === null) return words.toConfirm;
  return d.rate === "FOUR_CLASS_RATE" ? words.fourRate(money(d.price)) : money(d.price);
}

/** "$48.00", or a note when a class has no price set yet */
export function totalText(total: number | null, words: PriceWords = ENGLISH): string {
  return total === null ? words.totalToConfirm : money(total);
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
