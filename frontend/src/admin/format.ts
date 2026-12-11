// Small display helpers for the admin page.

export const DAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];

/** 1 -> "Monday" (ISO-8601 day numbers) */
export function dayName(dayOfWeek: number): string {
  return DAYS[dayOfWeek - 1] ?? `Day ${dayOfWeek}`;
}

/** 18.5 -> "$18.50" */
export function money(amount: number): string {
  return amount.toLocaleString("en-US", { style: "currency", currency: "USD" });
}

/** "19:30" -> "7:30 PM" */
export function time12(time: string): string {
  const [h = 0, m = 0] = time.split(":").map(Number);
  const suffix = h >= 12 ? "PM" : "AM";
  return `${h % 12 === 0 ? 12 : h % 12}:${String(m).padStart(2, "0")} ${suffix}`;
}

/** "2027-01" -> "January 2027" */
export function monthName(month: string): string {
  const [y = 1970, m = 1] = month.split("-").map(Number);
  return new Date(y, m - 1, 1).toLocaleDateString("en-US", { month: "long", year: "numeric" });
}

/** "2027-01-15" -> "Jan 15, 2027" */
export function shortDay(date: string): string {
  const [y = 1970, m = 1, d = 1] = date.split("-").map(Number);
  return new Date(y, m - 1, d).toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" });
}

/** ISO instant -> "Dec 4, 2026" */
export function shortInstant(instant: string): string {
  return new Date(instant).toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" });
}
