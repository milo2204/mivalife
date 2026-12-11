interface HeaderProps {
  /** prefix for the in-page links: "" on the home page, "/" on other pages so they lead back home */
  base?: string;
}

export default function Header({ base = "" }: HeaderProps) {
  return (
    <header className="header">
      <div className="container header__inner">
        <a href={`${base}#top`} className="logo" aria-label="MIVA LIFE home">
          MIVA LIFE
        </a>
        <nav className="nav" aria-label="Main">
          <a href={`${base}#classes`}>Classes</a>
          <a href={`${base}#about`}>About</a>
          <a href="/faq.html">FAQ</a>
        </nav>
      </div>
    </header>
  );
}
