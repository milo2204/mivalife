import { useEffect, useRef, useState, type KeyboardEvent, type TouchEvent } from "react";
import { getAnnouncements } from "../api";
import type { AnnouncementSlide } from "../types";
import { useLang } from "../i18n";

/** How long each slide shows before the next one, when playing. */
const SLIDE_MS = 7000;
/** A swipe shorter than this (px) is a tap, not a change of slide. */
const SWIPE_PX = 50;

function prefersReducedMotion(): boolean {
  return typeof window !== "undefined" && window.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true;
}

/** Links to other websites open in a new tab; this website's own ("/#classes", "#contact") in the same one. */
function isExternal(url: string): boolean {
  return /^https?:\/\//i.test(url) && !url.startsWith(window.location.origin);
}

/**
 * The announcements carousel above the Classes section. Slides are managed on the admin page
 * (Announcements); the section is left out when none is showing today. Plays by itself (except for
 * visitors who prefer reduced motion), pauses while hovered or focused, and has a pause button,
 * arrows, dots, swipe and the arrow keys.
 */
export default function Announcements() {
  const { t, lang } = useLang();
  const [slides, setSlides] = useState<AnnouncementSlide[]>([]);
  const [index, setIndex] = useState(0);
  // Stopped with the pause button (or by default for reduced motion)
  const [stopped, setStopped] = useState(prefersReducedMotion);
  // Paused for now: the pointer is over it or something in it has focus
  const [held, setHeld] = useState(false);
  const touchStart = useRef<number | null>(null);

  // The text comes from the server in the chosen language: load it again when it changes
  useEffect(() => {
    let cancelled = false;
    getAnnouncements()
      .then((data) => {
        if (!cancelled) setSlides(data);
      })
      .catch(() => {
        // No announcements is better than an error above the classes
        if (!cancelled) setSlides([]);
      });
    return () => {
      cancelled = true;
    };
  }, [lang]);

  const count = slides.length;
  const current = count === 0 ? 0 : Math.min(index, count - 1);
  const playing = count > 1 && !stopped && !held;

  useEffect(() => {
    if (!playing) return;
    const timer = window.setTimeout(() => setIndex((i) => (i + 1) % count), SLIDE_MS);
    return () => window.clearTimeout(timer);
  }, [playing, current, count]);

  if (count === 0) return null;

  function go(to: number) {
    setIndex(((to % count) + count) % count);
  }

  function onKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    if (event.key === "ArrowLeft") {
      event.preventDefault();
      go(current - 1);
    } else if (event.key === "ArrowRight") {
      event.preventDefault();
      go(current + 1);
    }
  }

  function onTouchStart(event: TouchEvent) {
    touchStart.current = event.touches[0]?.clientX ?? null;
  }

  function onTouchEnd(event: TouchEvent) {
    const start = touchStart.current;
    const end = event.changedTouches[0]?.clientX;
    touchStart.current = null;
    if (start === null || end === undefined || Math.abs(end - start) < SWIPE_PX) return;
    go(end < start ? current + 1 : current - 1);
  }

  return (
    <section className="announcements" id="announcements" aria-labelledby="announcements-title">
      <div className="container">
        <div className="announcements__head">
          {/*}<h2 id="announcements-title" className="eyebrow announcements__title">
            {t.announcements.title}
          </h2>
          {count > 1 && (
            // The slides' own labels ("2 of 3") say this to screen readers
            <p className="announcements__count" aria-hidden="true">
              <strong>{String(current + 1).padStart(2, "0")}</strong> / {String(count).padStart(2, "0")}
            </p>
          )}*/}
        </div>

        <div
          className={count > 1 ? "carousel carousel--many" : "carousel"}
          role="region"
          aria-roledescription={t.announcements.carousel}
          aria-labelledby="announcements-title"
          onMouseEnter={() => setHeld(true)}
          onMouseLeave={() => setHeld(false)}
          onFocus={() => setHeld(true)}
          onBlur={(event) => {
            if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setHeld(false);
          }}
          onKeyDown={onKeyDown}
        >
          <div
            className="carousel__viewport"
            onTouchStart={onTouchStart}
            onTouchEnd={onTouchEnd}
            // Announced as slides change only when the visitor changes them, not every few seconds
            aria-live={playing ? "off" : "polite"}
          >
            <div className="carousel__track" style={{ transform: `translateX(-${current * 100}%)` }}>
              {slides.map((s, i) => (
                <article
                  key={s.id}
                  className={s.imageUrl ? "announcement announcement--with-image" : "announcement"}
                  role="group"
                  aria-roledescription={t.announcements.slide}
                  aria-label={t.announcements.position(i + 1, count)}
                  aria-hidden={i !== current}
                  // Slides out of view can't be reached with Tab
                  inert={i !== current}
                >
                  {s.imageUrl && (
                    // alt="": the slide's title says what it is about
                    <img className="announcement__image" src={s.imageUrl} alt="" loading="lazy" decoding="async" />
                  )}
                  <div className="announcement__text">
                    <h3 className="announcement__title">{s.title}</h3>
                    {s.body && (
                      // Formatted on the admin page; the server keeps only safe tags (com.miva.admin.RichText)
                      <div className="announcement__body" dangerouslySetInnerHTML={{ __html: s.body }} />
                    )}
                    {s.linkUrl && s.linkLabel && (
                      <a
                        className="btn announcement__cta"
                        href={s.linkUrl}
                        {...(isExternal(s.linkUrl) ? { target: "_blank", rel: "noopener noreferrer" } : {})}
                      >
                        {s.linkLabel} <span aria-hidden="true">→</span>
                      </a>
                    )}
                  </div>
                </article>
              ))}
            </div>
          </div>

          {/* Left and right arrows on the slide's edges: there is more than one announcement */}
          {count > 1 && (
            <>
              <button
                type="button"
                className="carousel__arrow carousel__arrow--prev"
                onClick={() => go(current - 1)}
                aria-label={t.announcements.previous}
              >
                <Chevron direction="left" />
              </button>
              <button
                type="button"
                className="carousel__arrow carousel__arrow--next"
                onClick={() => go(current + 1)}
                aria-label={t.announcements.next}
              >
                <Chevron direction="right" />
              </button>
            </>
          )}
        </div>

        {count > 1 && (
          <div className="carousel__footer">
            <div className="carousel__dots">
              {slides.map((s, i) => (
                <button
                  key={s.id}
                  type="button"
                  className={i === current ? "carousel__dot carousel__dot--active" : "carousel__dot"}
                  onClick={() => go(i)}
                  aria-label={t.announcements.goTo(i + 1, s.title)}
                  aria-current={i === current ? "true" : undefined}
                />
              ))}
            </div>
            <button
              type="button"
              className="carousel__toggle"
              onClick={() => setStopped((v) => !v)}
              aria-label={stopped ? t.announcements.play : t.announcements.pause}
            >
              {stopped ? (
                <svg viewBox="0 0 24 24" width="14" height="14" aria-hidden="true">
                  <path d="M8 5v14l11-7z" fill="currentColor" />
                </svg>
              ) : (
                <svg viewBox="0 0 24 24" width="14" height="14" aria-hidden="true">
                  <path d="M7 5h3.5v14H7zM13.5 5H17v14h-3.5z" fill="currentColor" />
                </svg>
              )}
            </button>
          </div>
        )}
      </div>
    </section>
  );
}

/** A thin chevron for the carousel's arrows. */
function Chevron({ direction }: { direction: "left" | "right" }) {
  return (
    <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
      <path
        d={direction === "left" ? "M15 5l-7 7 7 7" : "M9 5l7 7-7 7"}
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
