// Date helpers shared by the Register and Reschedule calendars. Dates are "YYYY-MM-DD" strings in the
// studio's time zone, months are "YYYY-MM".

export const WEEKDAYS = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];

/** "2026-12" or "2026-12-08" -> [2026, 12, 8] (day 1 when missing) */
export function parts(value: string): [number, number, number] {
  const [year = 1970, month = 1, day = 1] = value.split("-").map(Number);
  return [year, month, day];
}

/** "2026-12" -> "December 2026" */
export function monthLabel(month: string): string {
  const [year, m] = parts(month);
  return new Date(year, m - 1, 1).toLocaleDateString("en-US", { month: "long", year: "numeric" });
}

/** "2026-12" + 1 -> "2027-01" */
export function addMonths(month: string, delta: number): string {
  const [year, m] = parts(month);
  const d = new Date(year, m - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

/** "2026-12-08" -> "Tuesday, December 8" */
export function longDate(date: string): string {
  const [year, m, day] = parts(date);
  return new Date(year, m - 1, day).toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" });
}

/** "2026-12-08" -> "Tue, Dec 8" */
export function shortDate(date: string): string {
  const [year, m, day] = parts(date);
  return new Date(year, m - 1, day).toLocaleDateString("en-US", { weekday: "short", month: "short", day: "numeric" });
}

/** Day cells for a month grid: leading blanks (null) so the 1st lands on its weekday, then "YYYY-MM-DD". */
export function monthCells(month: string): (string | null)[] {
  const [year, m] = parts(month);
  const firstWeekday = new Date(year, m - 1, 1).getDay();
  const days = new Date(year, m, 0).getDate();
  const cells: (string | null)[] = Array.from({ length: firstWeekday }, () => null);
  for (let day = 1; day <= days; day++) {
    cells.push(`${month}-${String(day).padStart(2, "0")}`);
  }
  return cells;
}

export function spotsText(spotsLeft: number): string {
  if (spotsLeft === 0) return "Full";
  return spotsLeft === 1 ? "1 spot left" : `${spotsLeft} spots left`;
}
