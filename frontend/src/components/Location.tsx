import { useLang } from "../i18n";

// ------------------------------------------------------------------
// Studio address: change these values and both map buttons update.
// (Placeholder address. Replace it with the real studio address.)
// ------------------------------------------------------------------
const STUDIO = {
  name: "Robert Guevara Community Center",
  street: "501 Florida Pkwy",
  city: "Kissimmee",
  state: "FL",
  zip: "34743",
};

const fullAddress = `${STUDIO.street}, ${STUDIO.city}, ${STUDIO.state} ${STUDIO.zip}`;
const searchText = encodeURIComponent(`${STUDIO.name}, ${fullAddress}`);
const addressText = encodeURIComponent(fullAddress);

// Opens the Maps app on iPhone, iPad and Mac; Apple Maps on the web elsewhere.
const appleMapsUrl = `https://maps.apple.com/search?query=${addressText}`;

// Opens the Google Maps app if installed (Android, iPhone), otherwise Google Maps in the browser.
// Searching "name, address" shows the business card once the studio is listed on Google.
const googleMapsUrl = `https://www.google.com/maps/search/?api=1&query=${searchText}`;

export default function Location() {
  const { t } = useLang();
  return (
    <div id="location" className="location">
      <h3 className="location__title">{t.location.title}</h3>
      <address className="location__address">
        {STUDIO.street}
        <br />
        {STUDIO.city}, {STUDIO.state} {STUDIO.zip}
      </address>
      <div className="location__links">
        <a className="btn btn--small btn--ghost" href={appleMapsUrl} target="_blank" rel="noopener noreferrer">
          {t.location.apple}
        </a>
        <a className="btn btn--small btn--ghost" href={googleMapsUrl} target="_blank" rel="noopener noreferrer">
          {t.location.google}
        </a>
      </div>
    </div>
  );
}
