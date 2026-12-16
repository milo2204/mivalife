import { useEffect, useRef } from "react";

/**
 * Makes links like https://miva-life.com/#classes land on their section when the page is first opened.
 *
 * The browser jumps to "#classes" while the page is still empty (React builds it afterwards, and the
 * classes arrive from the server later still), so without this the visitor stays at the top and only a
 * refresh seems to work. This jumps once, when `ready` first becomes true (the content is in place),
 * unless the visitor already scrolled by themselves meanwhile.
 */
export function useScrollToHash(ready: boolean) {
  const done = useRef(false);
  const visitorScrolled = useRef(false);

  // From page open: wheel, touch or keyboard means the visitor is moving the page themselves
  useEffect(() => {
    const moved = () => {
      visitorScrolled.current = true;
    };
    const events = ["wheel", "touchmove", "keydown"] as const;
    events.forEach((e) => window.addEventListener(e, moved, { passive: true }));
    return () => events.forEach((e) => window.removeEventListener(e, moved));
  }, []);

  useEffect(() => {
    if (!ready || done.current) return;
    done.current = true;
    const id = decodeURIComponent(window.location.hash.slice(1));
    if (!id || visitorScrolled.current) return;

    // A frame later, so the cards just rendered are laid out and the section is where it will stay
    const frame = requestAnimationFrame(() => {
      const target = document.getElementById(id);
      if (!target || visitorScrolled.current) return;
      // Straight there: a smooth scroll (index.css) could be cut short by images still loading
      const html = document.documentElement;
      const previous = html.style.scrollBehavior;
      html.style.scrollBehavior = "auto";
      target.scrollIntoView({ block: "start" });
      html.style.scrollBehavior = previous;
    });
    return () => cancelAnimationFrame(frame);
  }, [ready]);
}
