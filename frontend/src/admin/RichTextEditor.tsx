import { useEffect, useRef, useState, type ReactNode } from "react";
import { useEditor, useEditorState, EditorContent, type Editor } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import { Color, TextStyle } from "@tiptap/extension-text-style";
import Highlight from "@tiptap/extension-highlight";
import TextAlign from "@tiptap/extension-text-align";
import { HIGHLIGHTS, TEXT_COLORS } from "./richTextPalette";

interface RichTextEditorProps {
  /** HTML; "" = empty */
  value: string;
  /** HTML, or "" when the editor is empty */
  onChange: (html: string) => void;
  /** the field's name for screen readers, e.g. "Text" */
  label: string;
  lang?: string;
}

/**
 * The announcements' formatted-text editor (TipTap). Its toolbar only makes what the server keeps
 * (com.miva.admin.RichText cleans every save): headings, bold, italic, underline, strikethrough, the site's
 * text colors and highlights, alignment, lists, quotes, divider lines and links. The writing area looks like
 * a slide on the website (dark olive, light text, centered), so what is typed here is what visitors see.
 */
export default function RichTextEditor({ value, onChange, label, lang }: RichTextEditorProps) {
  const editor = useEditor({
    extensions: [
      StarterKit.configure({
        heading: { levels: [2, 3] },
        // Not offered: the website doesn't style them, and the server removes them
        code: false,
        codeBlock: false,
        link: {
          openOnClick: false,
          autolink: true,
          defaultProtocol: "https",
          protocols: ["mailto"],
          HTMLAttributes: { target: null, rel: null },
        },
      }),
      TextStyle,
      Color,
      Highlight.configure({ multicolor: true }),
      // Slides are centered: only another alignment is written into the text
      TextAlign.configure({ types: ["heading", "paragraph"], alignments: ["left", "center", "right"], defaultAlignment: "center" }),
    ],
    content: value,
    editorProps: {
      attributes: {
        class: "rich-text__area",
        role: "textbox",
        "aria-multiline": "true",
        "aria-label": label,
        ...(lang ? { lang } : {}),
      },
    },
    onUpdate: ({ editor }) => onChange(editor.isEmpty ? "" : editor.getHTML()),
  });

  return (
    <div className="rich-text">
      {editor && <Toolbar editor={editor} label={label} />}
      <EditorContent editor={editor} />
    </div>
  );
}

function Toolbar({ editor, label }: { editor: Editor; label: string }) {
  // Re-render the buttons' pressed state as the cursor moves
  const state = useEditorState({
    editor,
    selector: ({ editor: e }) => ({
      h2: e.isActive("heading", { level: 2 }),
      h3: e.isActive("heading", { level: 3 }),
      bold: e.isActive("bold"),
      italic: e.isActive("italic"),
      underline: e.isActive("underline"),
      strike: e.isActive("strike"),
      color: (e.getAttributes("textStyle").color as string | undefined) ?? null,
      highlight: e.isActive("highlight") ? ((e.getAttributes("highlight").color as string | undefined) ?? null) : null,
      left: e.isActive({ textAlign: "left" }),
      right: e.isActive({ textAlign: "right" }),
      bulletList: e.isActive("bulletList"),
      orderedList: e.isActive("orderedList"),
      quote: e.isActive("blockquote"),
      link: e.isActive("link"),
      empty: e.isEmpty,
    }),
  });
  const chain = () => editor.chain().focus();
  const centered = !state.left && !state.right;

  function setLink() {
    const previous = (editor.getAttributes("link").href as string | undefined) ?? "";
    const url = window.prompt(
      "Link address: a page of this website (e.g. /#classes), https://… or mailto:… Leave empty to remove the link.",
      previous,
    );
    if (url === null) return; // cancelled
    const href = url.trim();
    if (href === "") {
      chain().extendMarkRange("link").unsetLink().run();
      return;
    }
    if (!/^(\/(?!\/)|#|https?:\/\/|mailto:)/i.test(href)) {
      window.alert("Use a page of this website (starting with / or #), a full address starting with https://, or mailto:.");
      return;
    }
    chain().extendMarkRange("link").setLink({ href }).run();
  }

  return (
    <div className="rich-text__toolbar" role="toolbar" aria-label={`${label}: formatting`}>
      <Group>
        <Btn title="Heading" active={state.h2} onClick={() => chain().toggleHeading({ level: 2 }).run()} className="rich-text__btn--h">
          H<small>1</small>
        </Btn>
        <Btn title="Small heading" active={state.h3} onClick={() => chain().toggleHeading({ level: 3 }).run()} className="rich-text__btn--h">
          H<small>2</small>
        </Btn>
      </Group>
      <Group>
        <Btn title="Bold (Ctrl+B)" active={state.bold} onClick={() => chain().toggleBold().run()} className="rich-text__btn--bold">
          B
        </Btn>
        <Btn title="Italic (Ctrl+I)" active={state.italic} onClick={() => chain().toggleItalic().run()} className="rich-text__btn--italic">
          I
        </Btn>
        <Btn title="Underline (Ctrl+U)" active={state.underline} onClick={() => chain().toggleUnderline().run()} className="rich-text__btn--underline">
          U
        </Btn>
        <Btn title="Strikethrough" active={state.strike} onClick={() => chain().toggleStrike().run()} className="rich-text__btn--strike">
          S
        </Btn>
      </Group>
      <Group>
        <Swatches
          title="Text color"
          icon={<span className="rich-text__color-icon" style={{ borderBottomColor: state.color ?? "var(--beige)" }}>A</span>}
          colors={TEXT_COLORS}
          current={state.color}
          onPick={(c) => (c ? chain().setColor(c).run() : chain().unsetColor().run())}
        />
        <Swatches
          title="Highlight"
          icon={<span className="rich-text__highlight-icon" style={{ background: state.highlight ?? "transparent" }}>ab</span>}
          colors={HIGHLIGHTS}
          current={state.highlight}
          onPick={(c) => (c ? chain().setHighlight({ color: c }).run() : chain().unsetHighlight().run())}
        />
      </Group>
      <Group>
        <Btn title="Align left" active={state.left} onClick={() => chain().setTextAlign("left").run()}>
          <AlignIcon lines={["M4 6h16", "M4 10h10", "M4 14h16", "M4 18h10"]} />
        </Btn>
        <Btn title="Center (the slides' default)" active={centered} onClick={() => chain().unsetTextAlign().run()}>
          <AlignIcon lines={["M4 6h16", "M7 10h10", "M4 14h16", "M7 18h10"]} />
        </Btn>
        <Btn title="Align right" active={state.right} onClick={() => chain().setTextAlign("right").run()}>
          <AlignIcon lines={["M4 6h16", "M10 10h10", "M4 14h16", "M10 18h10"]} />
        </Btn>
      </Group>
      <Group>
        <Btn title="Bulleted list" active={state.bulletList} onClick={() => chain().toggleBulletList().run()}>
          <AlignIcon lines={["M9 6h11", "M9 12h11", "M9 18h11"]} dots={[[4.5, 6], [4.5, 12], [4.5, 18]]} />
        </Btn>
        <Btn title="Numbered list" active={state.orderedList} onClick={() => chain().toggleOrderedList().run()}>
          <span className="rich-text__btn-text">1.</span>
        </Btn>
        <Btn title="Quote" active={state.quote} onClick={() => chain().toggleBlockquote().run()}>
          <span className="rich-text__btn-text rich-text__btn--quote">“</span>
        </Btn>
        <Btn title="Divider line" active={false} onClick={() => chain().setHorizontalRule().run()}>
          <AlignIcon lines={["M4 12h16"]} />
        </Btn>
        <Btn title="Link" active={state.link} onClick={setLink}>
          <svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true">
            <path
              d="M10 14a4 4 0 0 0 5.66 0l3-3a4 4 0 0 0-5.66-5.66l-1 1M14 10a4 4 0 0 0-5.66 0l-3 3a4 4 0 0 0 5.66 5.66l1-1"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
            />
          </svg>
        </Btn>
      </Group>
      <Group>
        <Btn
          title="Clear formatting"
          active={false}
          disabled={state.empty}
          onClick={() => chain().unsetAllMarks().clearNodes().unsetTextAlign().run()}
        >
          <span className="rich-text__btn-text">Clear</span>
        </Btn>
      </Group>
    </div>
  );
}

function Group({ children }: { children: ReactNode }) {
  return <div className="rich-text__group">{children}</div>;
}

interface BtnProps {
  title: string;
  active: boolean;
  onClick: () => void;
  children: ReactNode;
  className?: string;
  disabled?: boolean;
}

function Btn({ title, active, onClick, children, className, disabled }: BtnProps) {
  return (
    <button
      type="button"
      className={["rich-text__btn", className, active ? "rich-text__btn--active" : ""].filter(Boolean).join(" ")}
      title={title}
      aria-label={title}
      aria-pressed={active}
      disabled={disabled}
      // Keep the text selected while clicking the button
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
    >
      {children}
    </button>
  );
}

interface SwatchesProps {
  title: string;
  icon: ReactNode;
  colors: readonly { name: string; value: string }[];
  /** the selection's color; null = none */
  current: string | null;
  /** a color, or null to remove it */
  onPick: (color: string | null) => void;
}

/** A button that opens a small palette of the site's colors. */
function Swatches({ title, icon, colors, current, onPick }: SwatchesProps) {
  const [open, setOpen] = useState(false);
  const box = useRef<HTMLDivElement>(null);

  // Close on a click elsewhere or Escape
  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent) => {
      if (!box.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") setOpen(false);
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  function pick(color: string | null) {
    onPick(color);
    setOpen(false);
  }

  return (
    <div className="rich-text__swatches" ref={box}>
      <button
        type="button"
        className={open || current ? "rich-text__btn rich-text__btn--active-soft" : "rich-text__btn"}
        title={title}
        aria-label={title}
        aria-haspopup="true"
        aria-expanded={open}
        onMouseDown={(e) => e.preventDefault()}
        onClick={() => setOpen((v) => !v)}
      >
        {icon}
        <svg viewBox="0 0 24 24" width="10" height="10" aria-hidden="true">
          <path d="M6 9l6 6 6-6" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" />
        </svg>
      </button>
      {open && (
        <div className="rich-text__palette" role="group" aria-label={title}>
          {colors.map((c) => (
            <button
              key={c.value}
              type="button"
              className={current === c.value ? "rich-text__swatch rich-text__swatch--current" : "rich-text__swatch"}
              style={{ background: c.value }}
              title={c.name}
              aria-label={c.name}
              aria-pressed={current === c.value}
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => pick(c.value)}
            />
          ))}
          <button
            type="button"
            className="rich-text__swatch rich-text__swatch--none"
            title="None"
            aria-label={`No ${title.toLowerCase()}`}
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => pick(null)}
          />
        </div>
      )}
    </div>
  );
}

/** Lines (and dots) drawn in a 24×24 icon: alignment, lists, divider. */
function AlignIcon({ lines, dots = [] }: { lines: string[]; dots?: [number, number][] }) {
  return (
    <svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true">
      {lines.map((d) => (
        <path key={d} d={d} stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
      ))}
      {dots.map(([x, y]) => (
        <circle key={`${x}-${y}`} cx={x} cy={y} r="1.5" fill="currentColor" />
      ))}
    </svg>
  );
}
