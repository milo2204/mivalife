export default function Header() {
  return (
    <header className="header">
      <div className="container header__inner">
        <a href="#top" className="logo" aria-label="MIVA LIFE home">
          MIVA LIFE
        </a>
        <nav className="nav" aria-label="Main">
          <a href="#classes">Classes</a>
          <a href="#contact" className="btn btn--small">
            Try a class
          </a>
        </nav>
      </div>
    </header>
  );
}
