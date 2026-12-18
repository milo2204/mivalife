import { useLang } from "../i18n";

// Hero photo lives in frontend/public. To change it, add the new file there
// and update HERO_IMAGE below. Portrait photos work best; the feet area stays in view.
// The hero's words are in i18n.tsx (hero), in English and Spanish.
const HERO_IMAGE = "/hero-barre.jpg";

export default function Hero() {
  const { t } = useLang();
  return (
    <section className="hero" id="top">
      <div className="container hero__inner">
        <div className="hero__text">
          <p className="eyebrow">{t.hero.eyebrow}</p>
          <h1>
            {t.hero.title}
            <br />
            <em>{t.hero.subtitle}</em>
          </h1>
          <p className="hero__lead">{t.hero.lead}</p>
          {/* STARTING DATE -> */}
          {/*}<h2>
            <em>
              {t.hero.freeBefore}
              <b>{t.hero.free}</b>
            </em>
          </h2>
          <h3>
            <em>{t.hero.starting}</em>
          </h3>*/}
          <p><a href="#location"><svg xmlns="http://w3.org" width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
               <path d="M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z"/>
             </svg> {t.hero.place}</a></p>
          <div className="hero__actions">
            <a href="#classes" className="btn">
              {t.hero.explore}
            </a>
            <a href="#contact" className="btn btn--ghost">
              {t.hero.ask}
            </a>
          </div>
        </div>

        <figure className="hero__media">
          <img src={HERO_IMAGE} alt={t.hero.imageAlt} width={550} height={825} />
        </figure>
      </div>
    </section>
  );
}
