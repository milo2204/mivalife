// Hero photo lives in frontend/public. To change it, add the new file there
// and update HERO_IMAGE below. Portrait photos work best; the feet area stays in view.
const HERO_IMAGE = "/hero-barre.jpg";
const HERO_IMAGE_ALT = "A dancer rising onto her toes while holding the ballet barre";

export default function Hero() {
  return (
    <section className="hero" id="top">
      <div className="container hero__inner">
        <div className="hero__text">
          <p className="eyebrow">MOVEMENT &bull; FITNESS &bull; WELLNESS</p>
          <h1>
            Move with intention.
            <br />
            <em>Build strength. Live in motion.</em>
          </h1>
          <p className="hero__lead">
            Discover a new way to stay fit with MIVA LIFE. Our Barre and MIVA Full Body classes combine strength training, full-body conditioning, flexibility, and purposeful movement to help you build a stronger, fitter body and improve your overall well-being.
            More than a workout, MIVA is a lifestyle in motion.
          </p>
          {/* STARTING DATE -> */}
          <h2><em>Starting January 12, 2027</em></h2>
          <p><a href="#location"><svg xmlns="http://w3.org" width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
               <path d="M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z"/>
             </svg> Kissimmee, Florida</a></p>
          <div className="hero__actions">
            <a href="#classes" className="btn">
              Explore Our Classes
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
