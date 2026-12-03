export default function Header() {
  return (
    <header className="header">
      <div className="container header__inner">
        <a href="#top" className="logo" aria-label="MIVA LIFE home">
          MIVA LIFE
        </a>
        <nav className="nav" aria-label="Main">
          <a href="#classes">Classes</a>
          <a href="#about">About</a>
          <a href="#login" className="btn btn--small">Log In</a>
        </nav>
      </div>
    </header>
  );
}
