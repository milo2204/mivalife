import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { setApiLanguage } from "./api";

/*
 * English / Spanish for the main page (index.html), everything that opens from it, the payment page, the registration page and the privacy policy. The EN | ES switch
 * in the header sets the language; the choice is remembered on the device (localStorage).
 *
 * Text typed in the admin page (class names, descriptions, levels, categories) comes from the server in
 * the chosen language: api.ts sends X-Miva-Lang, and the admin page has Spanish fields for it.
 * To change a translation, edit EN and ES below: they must have the same keys (TypeScript checks it).
 */

export type Lang = "en" | "es";

const STORAGE_KEY = "miva.lang";

function plural(n: number, one: string, many: string): string {
  return n === 1 ? one : many;
}

const EN = {
  locale: "en-US",
  pageTitle: "MIVA LIFE | Barre & Fitness Classes in Kissimmee, Florida",
  language: { label: "Language", en: "EN", es: "ES", switchTo: "Cambiar a español" },
  nav: { main: "Main", classes: "Classes", about: "About", faq: "FAQ", contact: "Contact Us", footer: "Footer", home: "MIVA LIFE home" },
  footer: { company: "MIVA Life LLC · Florida", privacy: "Privacy policy" },
  hero: {
    eyebrow: "MOVEMENT • FITNESS • WELLNESS",
    title: "Move with intention.",
    subtitle: "Build strength. Live in motion.",
    lead:
      "Discover a new way to stay fit with MIVA LIFE. Our Barre and MIVA Full Body classes combine strength training, full-body conditioning, flexibility, and purposeful movement to help you build a stronger, fitter body and improve your overall well-being. More than a workout, MIVA is a lifestyle in motion.",
    freeBefore: "Try your first class ",
    free: "FREE!",
    starting: "Starting January 12, 2027",
    place: "Kissimmee, Florida",
    explore: "Explore Our Classes",
    ask: "Ask a question",
    imageAlt: "A dancer rising onto her toes while holding the ballet barre",
  },
  announcements: {
    title: "Announcements",
    carousel: "carousel",
    slide: "slide",
    position: (n: number, total: number) => `${n} of ${total}`,
    previous: "Previous announcement",
    next: "Next announcement",
    goTo: (n: number, title: string) => `Show announcement ${n}: ${title}`,
    pause: "Pause the announcements",
    play: "Play the announcements",
  },
  classes: {
    title: "Classes",
    register: "Register Classes",
    reschedule: "Reschedule Classes",
    all: "All",
    filter: "Filter classes",
    loading: "Loading classes…",
    loadError: "We couldn't load the class list right now. Please refresh the page in a minute.",
  },
  card: {
    level: "Level",
    length: "Length",
    schedule: "Schedule",
    minutes: (n: number) => `${n} min`,
    register: "Register",
    registerMixed: "Register mixed classes",
  },
  calendar: {
    weekdays: ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"],
    previous: "Previous month",
    next: "Next month",
    loading: "Loading…",
    full: "Full",
    spotsLeft: (n: number) => (n === 1 ? "1 spot left" : `${n} spots left`),
    notOpen: (month: string) => `Registration for ${month} isn't open yet. Please check back soon.`,
    noMoreDates: "No more dates this month.",
    dayFull: ", full",
    dayClasses: (n: number) => `, ${n} ${plural(n, "class", "classes")}`,
    at: "at",
  },
  register: {
    allClasses: "All classes",
    titleFor: (name: string) => `Register for ${name}`,
    titleMixed: "Register for mixed classes",
    close: "Close",
    pickTimes: (date: string, mixed: boolean) => `${date}: pick one or more ${mixed ? "classes" : "times"}`,
    selected: (n: number) => (n === 1 ? "1 date selected" : `${n} dates selected`),
    remove: (what: string) => `Remove ${what}`,
    firstName: "First name",
    lastName: "Last name",
    email: "Email",
    phone: "Phone",
    optional: "(optional)",
    opening: "Opening payment…",
    submit: (n: number) => (n === 1 ? "Register for 1 class" : `Register for ${n} classes`),
    hint: "Pick one or more highlighted dates to register.",
    somethingWrong: "Something went wrong.",
    priceError: "Couldn't work out the price. Please try again.",
  },
  confirm: {
    title: "Confirm your registration",
    question: (n: number) =>
      `Are you sure you want to register for ${n === 1 ? "this class" : `these ${n} classes`}?`,
    working: "Working out the price…",
    total: "Total",
    bundleNote: "Each group of 4 dates of classes with the same price is a bundle at the 4-class rate.",
    back: "Go back",
    yes: "Yes, register",
  },
  price: {
    free: "Free · first class",
    toConfirm: "Price to be confirmed",
    fourRate: (amount: string) => `${amount} · 4-class rate`,
    totalToConfirm: "To be confirmed at the studio",
  },
  reschedule: {
    eyebrow: "Your classes",
    title: "Reschedule a class",
    changeTitle: (name: string) => `Change your ${name} class`,
    close: "Close",
    searchLabel: "Enter the email you registered with, or your first and last name",
    placeholder: "you@example.com or Ana Lopez",
    searching: "Searching…",
    find: "Find my classes",
    none: (name: string) => `Hi ${name}, you have no upcoming classes to change.`,
    list: (name: string) => `Hi ${name}, here are your upcoming classes:`,
    edit: "Edit",
    rules:
      "Classes can be moved to a date up to 30 days after you registered, and changed up to 1 hour before they start.",
    tryAgain: "Something went wrong. Please try again.",
    done: (className: string, from: string, fromTime: string, to: string, toTime: string) =>
      `Done! Your ${className} class moved from ${from} at ${fromTime} to ${to} at ${toTime}. We've emailed you the new date.`,
    nowLabel: "Now:",
    pickUpTo: "Pick a new date up to",
    yourClassNow: "Your class now",
    noOtherDates: "No other dates available this month.",
    pickTime: (date: string) => `${date}: pick a time`,
    back: "Back",
    changing: "Changing…",
    moveTo: (when: string) => `Move to ${when}`,
    pickNew: "Pick a new date",
  },
  contact: {
    title: "Have questions ?",
    intro:
      "If you have any questions please write to us with any inquiries and we'll reply back to your email as soon as possible.",
    name: "Name",
    email: "Email",
    phone: "Phone",
    optional: "(optional)",
    interested: "Interested in",
    general: "General Question",
    cancellation: "Cancellation",
    rescheduling: "Rescheduling",
    message: "Message",
    sending: "Sending…",
    send: "Send",
    thanks: "Thanks! We'll get back to you within a day.",
    error: "Something went wrong. Please try again.",
    emailMissing: "Please enter your email address.",
    emailInvalid: "Please enter a valid email address, like name@example.com.",
  },
  location: {
    title: "Visit the studio",
    apple: "Open in Apple Maps",
    google: "Open in Google Maps",
  },
  payment: {
    pageTitle: "Payment | MIVA LIFE",
    emptyTitle: "Nothing to pay for yet",
    emptyText: "Pick your classes on the home page to register.",
    seeClasses: "See the classes",
    step: "Almost done",
    title: "Choose how to pay",
    forWho: (name: string, email: string) =>
      `For ${name} (${email}). Your classes are booked once you complete your registration.`,
    working: "Working out the price…",
    priceError: "Couldn't work out the price. Please try again.",
    method: "Payment method",
    nothingToPay: "Nothing to pay: these are free first classes.",
    howPay: "How will you pay?",
    inPerson: "In person",
    inPersonText: "Pay at the studio before your first class.",
    zelle: "Pay through Zelle",
    zelleText: "Scan our QR code, pay now, and upload your receipt.",
    inPersonTitle: "Pay in person",
    inPersonNoteBefore: "When selecting in-person payment, ",
    inPersonNoteStrong: "your reservation is subject to availability",
    inPersonNoteAfter: ", as spots are confirmed in the order payments are received.",
    qrAlt: "MIVA LIFE Zelle QR code",
    zelleTitle: "Pay through Zelle",
    scanBefore: "Scan this QR code with your bank's app and send ",
    theTotal: "the total",
    scanAfter: " to MIVA LIFE through Zelle.",
    noScan:
      "If you can't scan the QR code just use the identifier MIVALIFE. The company name should appear as MIVA LIFE LLC.",
    memo: "Add a memo with your name to the payment.",
    screenshot: "When the payment is done, take a screenshot or photo of the receipt.",
    upload: "Upload it below, then complete your registration.",
    receipt: "Zelle receipt",
    receiptHint: "(PNG, JPEG, WEBP or HEIC, up to 5 MB)",
    receiptType: "Please choose an image of the receipt (PNG, JPEG, WEBP or HEIC).",
    receiptSize: "That image is bigger than 5 MB. Please choose a smaller one (a screenshot works well).",
    receiptAlt: "Your Zelle receipt",
    otherDates: "Pick other dates",
    back: "Back to classes",
    registering: "Registering…",
    complete: "Complete registration",
    tryAgain: "Something went wrong. Please try again.",
  },
  freeClass: {
    title: "Free class already used",
    text:
      "You can still register for these classes; those dates are charged at the class price (or the 4-class rate when you book 4 or more of them).",
    cancel: "Cancel",
    continue: "Continue registering",
  },
  summary: {
    classes: "Your classes",
    count: (n: number) => `(${n} ${plural(n, "class", "classes")})`,
    at: "at",
    cost: "Cost",
    bundle: (n: number | null) => `4-class bundle${n === null ? "" : ` ${n}`}`,
    subtotal: "Subtotal",
    free: "Free",
    toConfirm: "To be confirmed",
    total: "Total",
    freeNote: "Your first class of each class is free.",
  },
  registration: {
    pageTitle: "Your registration | MIVA LIFE",
    emptyTitle: "No registration to show",
    emptyText: "Pick your classes on the home page to register.",
    seeClasses: "See the classes",
    processing: "Your registration is being processed!",
    title: "Thank you for your registration.",
    zelleReceived: (email: string) => `We have received your registration. Your receipt is on the way to ${email}.`,
    inPersonReceived: (name: string, email: string) =>
      `For ${name}. A confirmation is on its way to ${email}. See you at the studio. Please arrive 10 minutes early.`,
    payment: "Payment",
    inPerson: "In person.",
    payAtStudio: (amount: string | null) =>
      `Please pay${amount === null ? "" : ` ${amount}`} at the studio before your first class.`,
    zelle: "Paid through Zelle.",
    zelleVerify: "We will send an email to your inbox when we have verified your payment.",
    zelleConfirm: "The studio will confirm your payment.",
    back: "Back to classes",
  },
  consent: {
    read: "I have read the",
    link: "privacy policy",
    register: "MIVA LIFE uses my details to manage my registration and contact me about my classes.",
    contact: "MIVA LIFE uses my details to answer my message.",
  },
  privacy: { pageTitle: "Privacy policy | MIVA LIFE" },
  errors: {
    requestFailed: (status: number) => `Request failed (${status})`,
  },
};

export type Dictionary = typeof EN;

const ES: Dictionary = {
  locale: "es-US",
  pageTitle: "MIVA LIFE | Clases de Barre y Fitness en Kissimmee, Florida",
  language: { label: "Idioma", en: "EN", es: "ES", switchTo: "Switch to English" },
  nav: { main: "Principal", classes: "Clases", about: "Nosotros", faq: "Preguntas", contact: "Contáctanos", footer: "Pie de página", home: "Inicio de MIVA LIFE" },
  footer: { company: "MIVA Life LLC · Florida", privacy: "Política de privacidad" },
  hero: {
    eyebrow: "MOVIMIENTO • FITNESS • BIENESTAR",
    title: "Muévete con intención.",
    subtitle: "Gana fuerza. Vive en movimiento.",
    lead:
      "Descubre una nueva forma de mantenerte en forma con MIVA LIFE. Nuestras clases de Barre y MIVA Full Body combinan entrenamiento de fuerza, acondicionamiento de todo el cuerpo, flexibilidad y movimiento con propósito para ayudarte a construir un cuerpo más fuerte y en forma, y mejorar tu bienestar general. Más que un entrenamiento, MIVA es un estilo de vida en movimiento.",
    freeBefore: "¡Prueba tu primera clase ",
    free: "GRATIS!",
    starting: "A partir del 12 de enero de 2027",
    place: "Kissimmee, Florida",
    explore: "Conoce nuestras clases",
    ask: "Haz una pregunta",
    imageAlt: "Una bailarina subiendo en puntas mientras se sostiene de la barra de ballet",
  },
  announcements: {
    title: "Anuncios",
    carousel: "carrusel",
    slide: "anuncio",
    position: (n: number, total: number) => `${n} de ${total}`,
    previous: "Anuncio anterior",
    next: "Anuncio siguiente",
    goTo: (n: number, title: string) => `Ver el anuncio ${n}: ${title}`,
    pause: "Pausar los anuncios",
    play: "Reproducir los anuncios",
  },
  classes: {
    title: "Clases",
    register: "Inscribirse",
    reschedule: "Cambiar clases",
    all: "Todas",
    filter: "Filtrar clases",
    loading: "Cargando clases…",
    loadError: "No pudimos cargar la lista de clases en este momento. Por favor actualiza la página en un minuto.",
  },
  card: {
    level: "Nivel",
    length: "Duración",
    schedule: "Horario",
    minutes: (n: number) => `${n} min`,
    register: "Inscribirse",
    registerMixed: "Inscribirse en varias clases",
  },
  calendar: {
    weekdays: ["Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"],
    previous: "Mes anterior",
    next: "Mes siguiente",
    loading: "Cargando…",
    full: "Llena",
    spotsLeft: (n: number) => (n === 1 ? "Queda 1 cupo" : `Quedan ${n} cupos`),
    notOpen: (month: string) => `La inscripción para ${month} aún no está abierta. Vuelve a consultar pronto.`,
    noMoreDates: "No hay más fechas este mes.",
    dayFull: ", llena",
    dayClasses: (n: number) => `, ${n} ${plural(n, "clase", "clases")}`,
    at: "a las",
  },
  register: {
    allClasses: "Todas las clases",
    titleFor: (name: string) => `Inscríbete en ${name}`,
    titleMixed: "Inscríbete en varias clases",
    close: "Cerrar",
    pickTimes: (date: string, mixed: boolean) => `${date}: elige ${mixed ? "una o más clases" : "uno o más horarios"}`,
    selected: (n: number) => (n === 1 ? "1 fecha seleccionada" : `${n} fechas seleccionadas`),
    remove: (what: string) => `Quitar ${what}`,
    firstName: "Nombre",
    lastName: "Apellido",
    email: "Correo electrónico",
    phone: "Teléfono",
    optional: "(opcional)",
    opening: "Abriendo el pago…",
    submit: (n: number) => (n === 1 ? "Inscribirme en 1 clase" : `Inscribirme en ${n} clases`),
    hint: "Elige una o más fechas resaltadas para inscribirte.",
    somethingWrong: "Algo salió mal.",
    priceError: "No pudimos calcular el precio. Por favor inténtalo de nuevo.",
  },
  confirm: {
    title: "Confirma tu inscripción",
    question: (n: number) =>
      `¿Seguro que quieres inscribirte en ${n === 1 ? "esta clase" : `estas ${n} clases`}?`,
    working: "Calculando el precio…",
    total: "Total",
    bundleNote: "Cada grupo de 4 fechas de clases con el mismo precio es un paquete con la tarifa de 4 clases.",
    back: "Volver",
    yes: "Sí, inscribirme",
  },
  price: {
    free: "Gratis · primera clase",
    toConfirm: "Precio por confirmar",
    fourRate: (amount: string) => `${amount} · tarifa de 4 clases`,
    totalToConfirm: "Por confirmar en el estudio",
  },
  reschedule: {
    eyebrow: "Tus clases",
    title: "Cambiar una clase",
    changeTitle: (name: string) => `Cambia tu clase de ${name}`,
    close: "Cerrar",
    searchLabel: "Escribe el correo electrónico con el que te inscribiste, o tu nombre y apellido",
    placeholder: "tu@ejemplo.com o Ana López",
    searching: "Buscando…",
    find: "Buscar mis clases",
    none: (name: string) => `Hola ${name}, no tienes próximas clases para cambiar.`,
    list: (name: string) => `Hola ${name}, estas son tus próximas clases:`,
    edit: "Cambiar",
    rules:
      "Las clases se pueden mover a una fecha hasta 30 días después de tu inscripción, y cambiar hasta 1 hora antes de que empiecen.",
    tryAgain: "Algo salió mal. Por favor inténtalo de nuevo.",
    done: (className: string, from: string, fromTime: string, to: string, toTime: string) =>
      `¡Listo! Tu clase de ${className} se movió del ${from} a las ${fromTime} al ${to} a las ${toTime}. Te enviamos la nueva fecha por correo.`,
    nowLabel: "Ahora:",
    pickUpTo: "Elige una nueva fecha hasta el",
    yourClassNow: "Tu clase actual",
    noOtherDates: "No hay otras fechas disponibles este mes.",
    pickTime: (date: string) => `${date}: elige un horario`,
    back: "Volver",
    changing: "Cambiando…",
    moveTo: (when: string) => `Mover al ${when}`,
    pickNew: "Elige una nueva fecha",
  },
  contact: {
    title: "¿Tienes preguntas?",
    intro:
      "Si tienes alguna pregunta, escríbenos y te responderemos a tu correo electrónico lo antes posible.",
    name: "Nombre",
    email: "Correo electrónico",
    phone: "Teléfono",
    optional: "(opcional)",
    interested: "Me interesa",
    general: "Pregunta general",
    cancellation: "Cancelación",
    rescheduling: "Cambio de clase",
    message: "Mensaje",
    sending: "Enviando…",
    send: "Enviar",
    thanks: "¡Gracias! Te responderemos en un día.",
    error: "Algo salió mal. Por favor inténtalo de nuevo.",
    emailMissing: "Por favor escribe tu correo electrónico.",
    emailInvalid: "Por favor escribe un correo electrónico válido, como nombre@ejemplo.com.",
  },
  location: {
    title: "Visita el estudio",
    apple: "Abrir en Apple Maps",
    google: "Abrir en Google Maps",
  },
  payment: {
    pageTitle: "Pago | MIVA LIFE",
    emptyTitle: "Aún no hay nada que pagar",
    emptyText: "Elige tus clases en la página principal para inscribirte.",
    seeClasses: "Ver las clases",
    step: "Casi listo",
    title: "Elige cómo pagar",
    forWho: (name: string, email: string) =>
      `Para ${name} (${email}). Tus clases quedan reservadas cuando completes tu inscripción.`,
    working: "Calculando el precio…",
    priceError: "No pudimos calcular el precio. Por favor inténtalo de nuevo.",
    method: "Forma de pago",
    nothingToPay: "Nada que pagar: son primeras clases gratis.",
    howPay: "¿Cómo vas a pagar?",
    inPerson: "En persona",
    inPersonText: "Paga en el estudio antes de tu primera clase.",
    zelle: "Pagar por Zelle",
    zelleText: "Escanea nuestro código QR, paga ahora y sube tu recibo.",
    inPersonTitle: "Pagar en persona",
    inPersonNoteBefore: "Al elegir el pago en persona, ",
    inPersonNoteStrong: "tu reserva está sujeta a disponibilidad",
    inPersonNoteAfter: ", ya que los cupos se confirman en el orden en que se reciben los pagos.",
    qrAlt: "Código QR de Zelle de MIVA LIFE",
    zelleTitle: "Pagar por Zelle",
    scanBefore: "Escanea este código QR con la app de tu banco y envía ",
    theTotal: "el total",
    scanAfter: " a MIVA LIFE por Zelle.",
    noScan:
      "Si no puedes escanear el código QR, usa el identificador MIVALIFE. El nombre de la empresa debe aparecer como MIVA LIFE LLC.",
    memo: "Agrega una nota con tu nombre al pago.",
    screenshot: "Cuando hayas pagado, toma una captura de pantalla o una foto del recibo.",
    upload: "Súbela aquí abajo y luego completa tu inscripción.",
    receipt: "Recibo de Zelle",
    receiptHint: "(PNG, JPEG, WEBP o HEIC, máximo 5 MB)",
    receiptType: "Por favor elige una imagen del recibo (PNG, JPEG, WEBP o HEIC).",
    receiptSize: "Esa imagen pesa más de 5 MB. Por favor elige una más pequeña (una captura de pantalla funciona bien).",
    receiptAlt: "Tu recibo de Zelle",
    otherDates: "Elegir otras fechas",
    back: "Volver a las clases",
    registering: "Inscribiendo…",
    complete: "Completar inscripción",
    tryAgain: "Algo salió mal. Por favor inténtalo de nuevo.",
  },
  freeClass: {
    title: "Clase gratis ya usada",
    text:
      "Aún puedes inscribirte en estas clases; esas fechas se cobran al precio de la clase (o con la tarifa de 4 clases cuando reservas 4 o más).",
    cancel: "Cancelar",
    continue: "Continuar la inscripción",
  },
  summary: {
    classes: "Tus clases",
    count: (n: number) => `(${n} ${plural(n, "clase", "clases")})`,
    at: "a las",
    cost: "Costo",
    bundle: (n: number | null) => `paquete de 4 clases${n === null ? "" : ` ${n}`}`,
    subtotal: "Subtotal",
    free: "Gratis",
    toConfirm: "Por confirmar",
    total: "Total",
    freeNote: "Tu primera clase de cada clase es gratis.",
  },
  registration: {
    pageTitle: "Tu inscripción | MIVA LIFE",
    emptyTitle: "No hay ninguna inscripción para mostrar",
    emptyText: "Elige tus clases en la página principal para inscribirte.",
    seeClasses: "Ver las clases",
    processing: "¡Tu inscripción se está procesando!",
    title: "Gracias por tu inscripción.",
    zelleReceived: (email: string) => `Recibimos tu inscripción. Tu recibo va en camino a ${email}.`,
    inPersonReceived: (name: string, email: string) =>
      `Para ${name}. Te enviamos una confirmación a ${email}. Nos vemos en el estudio. Por favor llega 10 minutos antes.`,
    payment: "Pago",
    inPerson: "En persona.",
    payAtStudio: (amount: string | null) =>
      `Por favor paga${amount === null ? "" : ` ${amount}`} en el estudio antes de tu primera clase.`,
    zelle: "Pagado por Zelle.",
    zelleVerify: "Te enviaremos un correo electrónico cuando hayamos verificado tu pago.",
    zelleConfirm: "El estudio confirmará tu pago.",
    back: "Volver a las clases",
  },
  consent: {
    read: "He leído la",
    link: "política de privacidad",
    register: "MIVA LIFE usa mis datos para gestionar mi inscripción y contactarme sobre mis clases.",
    contact: "MIVA LIFE usa mis datos para responder mi mensaje.",
  },
  privacy: { pageTitle: "Política de privacidad | MIVA LIFE" },
  errors: {
    requestFailed: (status: number) => `La solicitud falló (${status})`,
  },
};

const DICTIONARIES: Record<Lang, Dictionary> = { en: EN, es: ES };

function savedLang(): Lang {
  try {
    return localStorage.getItem(STORAGE_KEY) === "es" ? "es" : "en";
  } catch {
    return "en";
  }
}

interface LangContextValue {
  lang: Lang;
  t: Dictionary;
  /** null on pages without the EN | ES switch (they stay in English) */
  setLang: ((lang: Lang) => void) | null;
}

const LangContext = createContext<LangContextValue>({ lang: "en", t: EN, setLang: null });

interface LanguageProviderProps {
  children: ReactNode;
  /** the browser tab's title in the chosen language; default: the main page's */
  title?: (t: Dictionary) => string;
}

/**
 * Wraps a translated page (main, payment): provides the chosen language and keeps <html lang>, the
 * title and the API in step. Both pages share the choice (localStorage).
 */
export function LanguageProvider({ children, title = (t) => t.pageTitle }: LanguageProviderProps) {
  const [lang, setLangState] = useState<Lang>(savedLang);
  // Set before the children's first requests, so the class list comes back in the right language
  setApiLanguage(lang);

  useEffect(() => {
    document.documentElement.lang = lang;
    document.title = title(DICTIONARIES[lang]);
    // title: a new function each render; only the language matters
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [lang]);

  const value = useMemo<LangContextValue>(
    () => ({
      lang,
      t: DICTIONARIES[lang],
      setLang: (next: Lang) => {
        try {
          localStorage.setItem(STORAGE_KEY, next);
        } catch {
          // private mode: the choice just isn't remembered
        }
        setApiLanguage(next);
        setLangState(next);
      },
    }),
    [lang],
  );

  return <LangContext.Provider value={value}>{children}</LangContext.Provider>;
}

/** The current language and its text. English on pages without a LanguageProvider. */
export function useLang(): LangContextValue {
  return useContext(LangContext);
}

/** EN | ES buttons for the header; renders nothing on pages that aren't translated. */
export function LanguageSwitch() {
  const { lang, t, setLang } = useLang();
  if (!setLang) return null;
  return (
    <div className="lang-switch" role="group" aria-label={t.language.label}>
      {(["en", "es"] as const).map((option) => (
        <button
          key={option}
          type="button"
          className={lang === option ? "lang-switch__option lang-switch__option--active" : "lang-switch__option"}
          aria-pressed={lang === option}
          lang={option}
          title={option === "es" ? "Español" : "English"}
          onClick={() => setLang(option)}
        >
          {option === "en" ? t.language.en : t.language.es}
        </button>
      ))}
    </div>
  );
}
