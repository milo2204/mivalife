import { useEffect, useState } from "react";
import { getClasses } from "./api";
import type { DanceClass, LoadStatus } from "./types";
import { useLang } from "./i18n";
import { useScrollToHash } from "./scrollToHash";
import Header from "./components/Header";
import Hero from "./components/Hero";
import Announcements from "./components/Announcements";
import ClassList from "./components/ClassList";
import ContactForm from "./components/ContactForm";
import Footer from "./components/Footer";

export default function App() {
  const [classes, setClasses] = useState<DanceClass[]>([]);
  const [status, setStatus] = useState<LoadStatus>("loading");
  // The class text comes from the server in the chosen language: load it again when it changes
  const { lang } = useLang();
  // Shared links like /#classes: go to the section once the classes are in place
  useScrollToHash(status !== "loading");

  useEffect(() => {
    let cancelled = false;

    getClasses()
      .then((data) => {
        if (cancelled) return;
        setClasses(data);
        setStatus("ready");
      })
      .catch(() => {
        if (!cancelled) setStatus("error");
      });

    return () => {
      cancelled = true;
    };
  }, [lang]);

  return (
    <>
      <Header />
      <main>
        <Hero />
        <Announcements />
        <ClassList classes={classes} status={status} />
        <ContactForm classes={classes} />
      </main>
      <Footer />
    </>
  );
}
