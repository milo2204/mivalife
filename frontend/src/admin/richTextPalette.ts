// The announcement editor's color swatches. The server keeps only these colors
// (backend com.miva.admin.RichText: TEXT_COLORS and HIGHLIGHTS): change both together.
// Chosen to read well on the slides' dark olive panel.

export const TEXT_COLORS = [
  { name: "Beige", value: "#f6f1e8" },
  { name: "White", value: "#ffffff" },
  { name: "Light olive", value: "#c5d16a" },
  { name: "Gold", value: "#e8c872" },
  { name: "Coral", value: "#ff8a80" },
] as const;

export const HIGHLIGHTS = [
  { name: "Olive", value: "#78831e" },
  { name: "Brick", value: "#8c2f28" },
  { name: "Bronze", value: "#6b5a1e" },
] as const;
