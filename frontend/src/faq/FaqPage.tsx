import type { ReactNode } from "react";
import Footer from "../components/Footer";
import Header from "../components/Header";

interface Question {
  question: string;
  answer: ReactNode;
}

interface Topic {
  title: string;
  questions: Question[];
}

/*
 * The answers describe how the website works today. When a rule changes (prices, the 30-day window,
 * the policy in backend .../mail/CancellationPolicy.java), update the matching answer here too.
 */
const TOPICS: Topic[] = [
  {
    title: "Registering for classes",
    questions: [
      {
        question: "How do I register for a class?",
        answer: (
          <>
            Go to the <a href="/#classes">Classes</a> section and press <strong>Register Classes</strong>, or pick
            a class card. Choose the dates and times you want on the calendar, enter your name and email, then choose
            how you'd like to pay. You'll get a confirmation email with everything you booked.
          </>
        ),
      },
      {
        question: "Why can't I pick dates in some months?",
        answer:
          "We open registration one month at a time. If a month isn't open yet, its dates can't be booked. Check back soon, or contact us if you'd like to know when it opens.",
      },
      {
        question: "Is my first class free?",
        answer:
          "Yes. Your first class of each class style is free. When you register for a style you haven't taken with us before, the first date you pick is free and the rest are charged as usual. If you've already used the free class for a style, the site lets you know.",
      },
      {
        question: "What is a 4-class bundle?",
        answer:
          "When you book 4 dates of classes with the same price, in any combination (the same class 4 times, or a mix of classes), those 4 classes are charged at the lower 4-class rate. The site groups them for you automatically; you'll see the bundle and its total before you pay.",
      },
      {
        question: "What happens if a class is full?",
        answer:
          "Every date has a limited number of spots. Full dates can't be picked on the calendar, so choose another date or time.",
      },
    ],
  },
  {
    title: "Payment",
    questions: [
      {
        question: "How can I pay?",
        answer: (
          <>
            You can pay <strong>in person</strong> at the studio or <strong>through Zelle</strong>. You choose
            when you complete your registration.
          </>
        ),
      },
      {
        question: "How do I pay through Zelle?",
        answer: (
          <>
            Scan the Zelle QR code shown on the payment page with your bank's app, or send the payment to the
            identifier <strong>MIVALIFE</strong> (it should show as MIVA LIFE LLC). Add a memo with your name,
            take a screenshot of the receipt and upload it before completing your registration.
          </>
        ),
      },
      {
        question: "If I pay in person, is my spot guaranteed?",
        answer:
          "Not until you pay. With in-person payment your reservation is subject to availability, because spots are confirmed in the order payments are received.",
      },
      {
        question: "How do I know my payment was received?",
        answer:
          "Our team checks every payment. Once it's verified you'll get an email confirming it. If we can't verify a payment, we'll email you to let you know how to complete it.",
      },
    ],
  },
  {
    title: "Rescheduling and cancellations",
    questions: [
      {
        question: "Can I change the date of a class?",
        answer: (
          <>
            Yes. In the <a href="/#classes">Classes</a> section, press <strong>Reschedule Classes</strong>, enter
            the email address you registered with (or your first and last name), and press <strong>Edit</strong> on
            the class you want to move. Pick a new date and time and you'll get an email with the change.
          </>
        ),
      },
      {
        question: "Until when can I reschedule?",
        answer:
          "You can move a class to any available date up to 30 days after you registered. On the day of the class, changes must be made at least 1 hour before it starts. Changes after that can't be made.",
      },
      {
        question: "Can I cancel and get a refund?",
        answer:
          "All class payments are non-refundable, so no refunds are issued if you cancel. We encourage you to reschedule instead, so you can still enjoy the class you paid for.",
      },
      {
        question: "I can't reschedule on the website. What do I do?",
        answer: (
          <>
            We're happy to help. Send us the <a href="/#contact">contact form</a> or a message on our social media
            with your name, the email you registered with and the class you want to change, at least 1 hour before
            the class starts.
          </>
        ),
      },
    ],
  },
];

/** faq.html: frequently asked questions, grouped by topic, each answer opening under its question. */
export default function FaqPage() {
  return (
    <>
      <Header base="/" />
      <main className="container faq">
        <header className="faq__head">
          <h1>Frequently asked questions</h1>
          <p className="muted">
            Everything about registering, paying and changing your classes. Can't find your answer?{" "}
            <a href="/#contact">Send us a message</a>.
          </p>
        </header>

        {TOPICS.map((topic) => (
          <section key={topic.title} className="faq__topic">
            <h2>{topic.title}</h2>
            {topic.questions.map((q) => (
              <details key={q.question} className="faq__item">
                <summary>{q.question}</summary>
                <div className="faq__answer">{q.answer}</div>
              </details>
            ))}
          </section>
        ))}
      </main>
      <Footer base="/" />
    </>
  );
}
