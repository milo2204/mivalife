import { useEffect, useState } from "react";
import { getClasses } from "./api";
import type { DanceClass, LoadStatus } from "./types";
import Header from "./components/Header";
import Hero from "./components/Hero";
import ClassList from "./components/ClassList";
import ContactForm from "./components/ContactForm";
import Footer from "./components/Footer";

export default function App() {
  const [classes, setClasses] = useState<DanceClass[]>([]);
  const [status, setStatus] = useState<LoadStatus>("loading");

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
  }, []);

  return (
    <>
      <Header />
      <main>
        <Hero />
        <ClassList classes={classes} status={status} />
        <ContactForm classes={classes} />
      </main>
      <Footer />
    </>
  );
}
