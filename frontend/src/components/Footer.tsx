export default function Footer() {
  return (
    <footer className="footer">
      <div className="container footer__inner">
        <span className="logo logo--small">MIVA LIFE</span>
        <span>© {new Date().getFullYear()} MIVA Life LLC · Florida</span>
      </div>
    </footer>
  );
}
