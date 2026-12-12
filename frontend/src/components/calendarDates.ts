// Date helpers shared by the Register and Reschedule calendars. Dates are "YYYY-MM-DD" strings in the
// studio's time zone, months are "YYYY-MM".

// Weekday names and the "spots left" wording are in i18n.tsx (calendar), in English and Spanish.

/** "2026-12" or "2026-12-08" -> [2026, 12, 8] (day 1 when missing) */
export function parts(value: string): [number, number, number] {
  const [year = 1970, month = 1, day = 1] = value.split("-").map(Number);
  return [year, month, day];
}

/** "2026-12" -> "December 2026" ("Diciembre de 2026" with locale "es-US") */
export function monthLabel(month: string, locale = "en-US"): string {
  const [year, m] = parts(month);
  const label = new Date(year, m - 1, 1).toLocaleDateString(locale, { month: "long", year: "numeric" });
  return label.charAt(0).toLocaleUpperCase(locale) + label.slice(1);
}

/** "2026-12" + 1 -> "2027-01" */
export function addMonths(month: string, delta: number): string {
  const [year, m] = parts(month);
  const d = new Date(year, m - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

/** "2026-12-08" -> "Tuesday, December 8" ("martes, 8 de diciembre" with locale "es-US") */
export function longDate(date: string, locale = "en-US"): string {
  const [year, m, day] = parts(date);
  return new Date(year, m - 1, day).toLocaleDateString(locale, { weekday: "long", month: "long", day: "numeric" });
}

/** "2026-12-08" -> "Tue, Dec 8" ("mar, 8 dic" with locale "es-US") */
export function shortDate(date: string, locale = "en-US"): string {
  const [year, m, day] = parts(date);
  return new Date(year, m - 1, day)
    .toLocaleDateString(locale, { weekday: "short", month: "short", day: "numeric" })
    .replace(/\./g, "");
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
