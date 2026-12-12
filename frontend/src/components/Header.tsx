import { LanguageSwitch, useLang } from "../i18n";

/** The MIVA LIFE logo, in frontend/public (transparent background). The footer uses it too. */
export const LOGO = "/MIVA_LIFE_logo_principal.png";

interface HeaderProps {
  /** prefix for the in-page links: "" on the home page, "/" on other pages so they lead back home */
  base?: string;
}

export default function Header({ base = "" }: HeaderProps) {
  const { t } = useLang();
  return (
    <header className="header">
      <div className="container header__inner">
        <a href={`${base}#top`} className="logo" aria-label={t.nav.home}>
          {/* The link's aria-label names it, so the image itself is decorative */}
          <img className="logo__img" src={LOGO} alt="" width={4000} height={3123} />
        </a>
        <nav className="nav" aria-label={t.nav.main}>
          <a href={`${base}#classes`}>{t.nav.classes}</a>
          <a href={`${base}#about`}>{t.nav.about}</a>
          <a href="/faq.html">{t.nav.faq}</a>
          {/* EN | ES: only on the main page (the other pages are English) */}
          <LanguageSwitch />
        </nav>
      </div>
    </header>
  );
}
