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

/** One 4-class bundle: 4 dates of classes with the same prices (one class, or a mix). */
export interface Bundle {
  number: number;
  dates: BookedDate[];
  subtotal: number | null;
  /** the class's name when all 4 dates are of one class; null = a mix of classes */
  className: string | null;
}

/** The priced dates' bundles, by bundle number. */
export function bundlesOf(dates: BookedDate[]): Bundle[] {
  const numbers = [...new Set(dates.flatMap((d) => (d.bundle === null ? [] : [d.bundle])))].sort((a, b) => a - b);
  return numbers.map((number) => {
    const inBundle = dates.filter((d) => d.bundle === number);
    const names = new Set(inBundle.map((d) => d.className));
    return {
      number,
      dates: inBundle,
      subtotal: sumOf(inBundle),
      className: names.size === 1 ? inBundle[0]!.className : null,
    };
  });
}
