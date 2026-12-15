import { useLang } from "../i18n";
import { LOGO } from "./Header";

interface FooterProps {
  /** prefix for the in-page links: "" on the home page, "/" on other pages so they lead back home */
  base?: string;
}

/** Same menu as the header: keep the two in step. */
export default function Footer({ base = "" }: FooterProps) {
  const { t } = useLang();
  return (
    <footer className="footer">
      <div className="container footer__inner">
        <a href={`${base}#top`} className="logo logo--small" aria-label={t.nav.home}>
          {/* Shown in one light colour on the dark footer (index.css, .footer .logo__img) */}
          <img className="logo__img" src={LOGO} alt="" width={4000} height={3123} loading="lazy" />
        </a>
        <nav className="footer__nav" aria-label={t.nav.footer}>
          <a href={`${base}#classes`}>{t.nav.classes}</a>
          <a href={`${base}#about`}>{t.nav.about}</a>
          <a href={`${base}#contact`}>{t.nav.contact}</a>
          <a href="/faq.html">{t.nav.faq}</a>
          <a href="/privacy.html">{t.footer.privacy}</a>
        </nav>
        <span>
          © {new Date().getFullYear()} {t.footer.company}
        </span>
      </div>
    </footer>
  );
}
