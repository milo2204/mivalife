// Hero photo lives in frontend/public. To change it, add the new file there
// and update HERO_IMAGE below. Portrait photos work best; the feet area stays in view.
const HERO_IMAGE = "/hero-barre.jpg";
const HERO_IMAGE_ALT = "A dancer rising onto her toes while holding the ballet barre";

export default function Hero() {
  return (
    <section className="hero" id="top">
      <div className="container hero__inner">
        <div className="hero__text">
          <p className="eyebrow">Dance &amp; fitness studio</p>
          <h1>
            From the barre
            <br />
            <em>to the dance floor.</em>
          </h1>
          <p className="hero__lead">
            Barre and ballet for strength and grace. Hip hop, merengue, bachata and reggaeton for pure joy.
            Every level welcome, taught by a husband-and-wife team who love to move.
          </p>
          <div className="hero__actions">
            <a href="#classes" className="btn">
              See the classes
            </a>
            <a href="#contact" className="btn btn--ghost">
              Ask a question
            </a>
          </div>
        </div>

        <figure className="hero__media">
          <img src={HERO_IMAGE} alt={HERO_IMAGE_ALT} width={550} height={825} />
        </figure>
      </div>
    </section>
  );
}
