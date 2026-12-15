import type { ReactNode } from "react";
import Footer from "../components/Footer";
import Header from "../components/Header";
import { useLang, type Lang } from "../i18n";

/*
 * The privacy policy (GDPR), in English and Spanish. It describes what the website does today: when
 * that changes (new data, new services, retention), update both languages here. When a change matters
 * to people who already accepted, also change UPDATED and backend .../privacy/PrivacyPolicy.java VERSION.
 *
 * The retention periods come from the code: contact messages backend .../privacy/PrivacyCleanup.java
 * (miva.privacy.message-retention-days), password links the same job, erasure .../PrivacyRequests.java.
 */
const UPDATED = "2026-12-14";
const EMAIL = "info@miva-life.com";

interface Section {
  title: string;
  body: ReactNode;
}

interface Policy {
  title: string;
  updated: string;
  intro: ReactNode;
  sections: Section[];
}

const mail = (
  <a href={`mailto:${EMAIL}`}>
    {EMAIL}
  </a>
);

function updatedOn(locale: string): string {
  return new Date(`${UPDATED}T12:00:00`).toLocaleDateString(locale, { year: "numeric", month: "long", day: "numeric" });
}

const EN: Policy = {
  title: "Privacy policy",
  updated: `Last updated ${updatedOn("en-US")}`,
  intro: (
    <>
      This policy explains what personal data MIVA LIFE collects through this website, why, how long we keep it and
      the rights you have over it, including under the EU General Data Protection Regulation (GDPR). Questions? Write
      to {mail}.
    </>
  ),
  sections: [
    {
      title: "Who is responsible for your data",
      body: (
        <p>
          MIVA Life LLC ("MIVA LIFE", "we"), a movement and fitness studio in Kissimmee, Florida, United States, is
          responsible for your personal data (the "data controller"). You can reach us about anything in this policy
          at {mail}.
        </p>
      ),
    },
    {
      title: "What we collect and why",
      body: (
        <>
          <p>We only collect what you give us, for these purposes:</p>
          <ul>
            <li>
              <strong>Registering for classes:</strong> your first and last name, email, phone number (optional), the
              classes and dates you pick, their price, how you pay and whether your payment was verified. We use them
              to book your spot, send your confirmation, tell you about changes to your classes and check your
              payment. Legal basis: performing our agreement with you (GDPR Art. 6(1)(b)).
            </li>
            <li>
              <strong>Zelle receipts:</strong> if you pay through Zelle, the image of your receipt is emailed to the
              studio so we can check the payment. It is never stored on this website or in our database.
            </li>
            <li>
              <strong>Contact form:</strong> your name, email, phone number (optional), topic and message, to answer
              you. Legal basis: taking steps at your request before an agreement, and our legitimate interest in
              answering questions (Art. 6(1)(b) and (f)).
            </li>
            <li>
              <strong>Your privacy confirmation:</strong> when you ticked "I have read the privacy policy" and which
              version you read, so we can show that you were informed (Art. 6(1)(c)).
            </li>
            <li>
              <strong>Staff accounts:</strong> for staff who sign in to the studio's admin page, their name, email,
              role and last sign-in.
            </li>
            <li>
              <strong>Technical logs:</strong> our server records technical details of requests (such as the time and
              IP address) to keep the website secure and working. Email addresses in our logs are mostly hidden.
              Legal basis: our legitimate interest in a secure website (Art. 6(1)(f)).
            </li>
          </ul>
          <p>
            We don't sell your data, use it for advertising or make automated decisions about you. We don't send
            marketing emails.
          </p>
        </>
      ),
    },
    {
      title: "Cookies and storage on your device",
      body: (
        <>
          <p>
            This website uses no analytics, advertising or tracking cookies, and loads nothing from other companies:
            even our fonts are served from our own website. It only stores what it needs to work:
          </p>
          <ul>
            <li>
              <strong>Your language choice</strong> (English or Spanish), kept in your browser so the next page opens
              in the same language.
            </li>
            <li>
              <strong>Your registration in progress</strong>, kept in your browser tab while you go from choosing
              classes to paying; it is removed when you close the tab.
            </li>
            <li>
              <strong>For staff only:</strong> a sign-in cookie and a security cookie that protects the admin page's
              forms, while signed in.
            </li>
          </ul>
          <p>
            Because these are strictly necessary for the website to work, they don't need your consent. The "Open in
            Apple Maps" and "Open in Google Maps" links only contact those services if you click them.
          </p>
        </>
      ),
    },
    {
      title: "Who else sees your data",
      body: (
        <>
          <p>Only the studio's staff, and these service providers that work for us:</p>
          <ul>
            <li>our hosting provider, whose server runs this website and its database;</li>
            <li>our email provider, which delivers the emails we send you and the studio.</li>
          </ul>
          <p>
            When you pay through Zelle, the payment is handled by your bank and Zelle under their own privacy
            policies; we only see the receipt you upload. We share data with authorities only when the law requires
            it.
          </p>
        </>
      ),
    },
    {
      title: "Where your data is processed",
      body: (
        <p>
          The studio and the servers this website uses are in the United States, so your data is processed there. If
          you write to us or register from outside the United States, sending your details to us is necessary to
          provide the classes or answer you have asked for (GDPR Art. 49(1)(b)).
        </p>
      ),
    },
    {
      title: "How long we keep it",
      body: (
        <table className="privacy__table">
          <thead>
            <tr>
              <th>Data</th>
              <th>Kept for</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>Contact form messages</td>
              <td>One year, then deleted automatically.</td>
            </tr>
            <tr>
              <td>Registrations and payments</td>
              <td>
                While you take classes with us, and afterwards for as long as our accounting and tax obligations
                require, unless you ask us to erase them. After erasure, the amounts and payment status of your
                classes stay in our accounts without your name, email or phone.
              </td>
            </tr>
            <tr>
              <td>"Set your password" links (staff)</td>
              <td>They work for 15 minutes and are deleted a day after they expire.</td>
            </tr>
            <tr>
              <td>Staff accounts</td>
              <td>Until the account is deleted.</td>
            </tr>
          </tbody>
        </table>
      ),
    },
    {
      title: "Your rights",
      body: (
        <>
          <p>You have the right to:</p>
          <ul>
            <li>get a copy of the personal data we hold about you (we send it as a file you can reuse elsewhere);</li>
            <li>have incorrect data corrected;</li>
            <li>have your data erased;</li>
            <li>restrict or object to how we use your data;</li>
            <li>withdraw a consent you gave, at any time;</li>
            <li>
              complain to a data protection authority, such as the one in the EU country where you live or work.
            </li>
          </ul>
          <p>
            To use any of these rights, email {mail} from the address you registered or wrote with. We answer within
            one month, and may ask you to confirm who you are first. It's free.
          </p>
        </>
      ),
    },
    {
      title: "Changes to this policy",
      body: (
        <p>
          When this policy changes, we update the date at the top of this page. If a change matters for how we use
          your data, we'll ask you to read and accept the new version the next time you register or write to us.
        </p>
      ),
    },
  ],
};

const ES: Policy = {
  title: "Política de privacidad",
  updated: `Última actualización: ${updatedOn("es-US")}`,
  intro: (
    <>
      Esta política explica qué datos personales recopila MIVA LIFE a través de este sitio web, para qué, cuánto
      tiempo los guardamos y qué derechos tienes sobre ellos, incluidos los del Reglamento General de Protección de
      Datos de la UE (RGPD). ¿Preguntas? Escríbenos a {mail}.
    </>
  ),
  sections: [
    {
      title: "Quién es responsable de tus datos",
      body: (
        <p>
          MIVA Life LLC ("MIVA LIFE", "nosotros"), un estudio de movimiento y fitness en Kissimmee, Florida, Estados
          Unidos, es el responsable de tus datos personales (el "responsable del tratamiento"). Puedes escribirnos
          sobre cualquier punto de esta política a {mail}.
        </p>
      ),
    },
    {
      title: "Qué recopilamos y para qué",
      body: (
        <>
          <p>Solo recopilamos lo que tú nos das, para estos fines:</p>
          <ul>
            <li>
              <strong>Inscripción en clases:</strong> tu nombre y apellido, correo electrónico, teléfono (opcional),
              las clases y fechas que eliges, su precio, cómo pagas y si tu pago fue verificado. Los usamos para
              reservar tu lugar, enviarte la confirmación, avisarte de cambios en tus clases y verificar tu pago. Base
              legal: cumplir nuestro acuerdo contigo (RGPD art. 6(1)(b)).
            </li>
            <li>
              <strong>Recibos de Zelle:</strong> si pagas por Zelle, la imagen de tu recibo se envía por correo al
              estudio para verificar el pago. Nunca se guarda en este sitio web ni en nuestra base de datos.
            </li>
            <li>
              <strong>Formulario de contacto:</strong> tu nombre, correo, teléfono (opcional), tema y mensaje, para
              responderte. Base legal: tomar medidas a tu pedido antes de un acuerdo, y nuestro interés legítimo en
              responder preguntas (art. 6(1)(b) y (f)).
            </li>
            <li>
              <strong>Tu confirmación de privacidad:</strong> cuándo marcaste "He leído la política de privacidad" y
              qué versión leíste, para poder demostrar que fuiste informado (art. 6(1)(c)).
            </li>
            <li>
              <strong>Cuentas del personal:</strong> para el personal que entra a la página de administración del
              estudio, su nombre, correo, rol y último inicio de sesión.
            </li>
            <li>
              <strong>Registros técnicos:</strong> nuestro servidor registra detalles técnicos de las solicitudes
              (como la hora y la dirección IP) para mantener el sitio seguro y funcionando. Los correos electrónicos
              en nuestros registros aparecen casi ocultos. Base legal: nuestro interés legítimo en un sitio seguro
              (art. 6(1)(f)).
            </li>
          </ul>
          <p>
            No vendemos tus datos, no los usamos para publicidad ni tomamos decisiones automatizadas sobre ti. No
            enviamos correos de marketing.
          </p>
        </>
      ),
    },
    {
      title: "Cookies y almacenamiento en tu dispositivo",
      body: (
        <>
          <p>
            Este sitio no usa cookies de analítica, publicidad ni seguimiento, y no carga nada de otras empresas:
            incluso nuestras fuentes se sirven desde nuestro propio sitio. Solo guarda lo que necesita para funcionar:
          </p>
          <ul>
            <li>
              <strong>Tu idioma</strong> (inglés o español), guardado en tu navegador para que la siguiente página se
              abra en el mismo idioma.
            </li>
            <li>
              <strong>Tu inscripción en curso</strong>, guardada en la pestaña de tu navegador mientras pasas de
              elegir clases a pagar; se borra al cerrar la pestaña.
            </li>
            <li>
              <strong>Solo para el personal:</strong> una cookie de inicio de sesión y una cookie de seguridad que
              protege los formularios de la página de administración, mientras tiene la sesión iniciada.
            </li>
          </ul>
          <p>
            Como son estrictamente necesarias para que el sitio funcione, no requieren tu consentimiento. Los enlaces
            "Abrir en Apple Maps" y "Abrir en Google Maps" solo contactan esos servicios si haces clic en ellos.
          </p>
        </>
      ),
    },
    {
      title: "Quién más ve tus datos",
      body: (
        <>
          <p>Solo el personal del estudio, y estos proveedores que trabajan para nosotros:</p>
          <ul>
            <li>nuestro proveedor de hosting, cuyo servidor ejecuta este sitio y su base de datos;</li>
            <li>nuestro proveedor de correo, que entrega los correos que te enviamos a ti y al estudio.</li>
          </ul>
          <p>
            Cuando pagas por Zelle, el pago lo gestionan tu banco y Zelle según sus propias políticas de privacidad;
            nosotros solo vemos el recibo que subes. Compartimos datos con autoridades solo cuando la ley lo exige.
          </p>
        </>
      ),
    },
    {
      title: "Dónde se tratan tus datos",
      body: (
        <p>
          El estudio y los servidores que usa este sitio están en Estados Unidos, así que tus datos se tratan allí. Si
          nos escribes o te inscribes desde fuera de Estados Unidos, enviarnos tus datos es necesario para darte las
          clases o la respuesta que pediste (RGPD art. 49(1)(b)).
        </p>
      ),
    },
    {
      title: "Cuánto tiempo los guardamos",
      body: (
        <table className="privacy__table">
          <thead>
            <tr>
              <th>Datos</th>
              <th>Se guardan</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>Mensajes del formulario de contacto</td>
              <td>Un año, y luego se borran automáticamente.</td>
            </tr>
            <tr>
              <td>Inscripciones y pagos</td>
              <td>
                Mientras tomas clases con nosotros, y después el tiempo que exijan nuestras obligaciones contables y
                fiscales, a menos que nos pidas borrarlos. Tras el borrado, los montos y el estado de pago de tus
                clases quedan en nuestras cuentas sin tu nombre, correo ni teléfono.
              </td>
            </tr>
            <tr>
              <td>Enlaces para "crear tu contraseña" (personal)</td>
              <td>Funcionan 15 minutos y se borran un día después de vencer.</td>
            </tr>
            <tr>
              <td>Cuentas del personal</td>
              <td>Hasta que se borra la cuenta.</td>
            </tr>
          </tbody>
        </table>
      ),
    },
    {
      title: "Tus derechos",
      body: (
        <>
          <p>Tienes derecho a:</p>
          <ul>
            <li>
              obtener una copia de los datos personales que tenemos sobre ti (te la enviamos en un archivo que puedes
              usar en otro lugar);
            </li>
            <li>que se corrijan los datos incorrectos;</li>
            <li>que se borren tus datos;</li>
            <li>limitar u oponerte a cómo usamos tus datos;</li>
            <li>retirar en cualquier momento un consentimiento que hayas dado;</li>
            <li>
              presentar una reclamación ante una autoridad de protección de datos, como la del país de la UE donde
              vives o trabajas.
            </li>
          </ul>
          <p>
            Para ejercer cualquiera de estos derechos, escribe a {mail} desde el correo con el que te inscribiste o
            nos escribiste. Respondemos en un plazo de un mes y es posible que primero te pidamos confirmar tu
            identidad. Es gratis.
          </p>
        </>
      ),
    },
    {
      title: "Cambios a esta política",
      body: (
        <p>
          Cuando esta política cambie, actualizaremos la fecha al inicio de esta página. Si un cambio afecta cómo
          usamos tus datos, te pediremos leer y aceptar la nueva versión la próxima vez que te inscribas o nos
          escribas.
        </p>
      ),
    },
  ],
};

const POLICIES: Record<Lang, Policy> = { en: EN, es: ES };

export default function PrivacyPage() {
  const { lang } = useLang();
  const policy = POLICIES[lang];
  return (
    <>
      <Header base="/" />
      <main className="container faq privacy">
        <header className="faq__head">
          <p className="muted privacy__updated">{policy.updated}</p>
          <h1>{policy.title}</h1>
          <p className="muted">{policy.intro}</p>
        </header>

        {policy.sections.map((section) => (
          <section key={section.title} className="faq__topic">
            <h2>{section.title}</h2>
            {section.body}
          </section>
        ))}
      </main>
      <Footer base="/" />
    </>
  );
}
