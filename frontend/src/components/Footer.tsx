interface FooterProps {
  /** prefix for the in-page links: "" on the home page, "/" on other pages so they lead back home */
  base?: string;
}

/** Same menu as the header: keep the two in step. */
export default function Footer({ base = "" }: FooterProps) {
  return (
    <footer className="footer">
      <div className="container footer__inner">
        <a href={`${base}#top`} className="logo logo--small" aria-label="MIVA LIFE home">
          MIVA LIFE
        </a>
        <nav className="footer__nav" aria-label="Footer">
          <a href={`${base}#classes`}>Classes</a>
          <a href={`${base}#about`}>About</a>
          <a href="/faq.html">FAQ</a>
        </nav>
        <span>© {new Date().getFullYear()} MIVA Life LLC · Florida</span>
      </div>
    </footer>
  );
}
