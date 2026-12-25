# Murut language learning

**Learn Murut** is an Android app that teaches Murut (Lun Bawang), a language of Temburong in Brunei, through English.

> **This is a test version, not a full release.** It is a working model of the features planned for the project, to be used as a reference. There is no sound yet, and no Murut speaker from Temburong has checked the words.

![Five screens of the app: lessons, a picture question, a sentence question, practice, and the word list](docs/screenshots.png)

## Demo

![Short moving preview of the app](docs/demo.gif)

[Watch the full demo video](docs/demo.mp4). It was recorded on a virtual phone, sped up, with waiting time cut out.

## What the app does

- **Lessons:** 15 lessons with 65 words and 14 sentences. Each finished lesson opens the next one.
- **Five kinds of question:** choose the picture, choose the meaning, match the pairs, build the English sentence, and fill the gap.
- **Mistakes come back:** a question answered wrongly returns at the end of the lesson.
- **Flashcards:** each word you remember comes back after a longer wait: 1, 3, 7, 14, then 30 days. Words you missed come first.
- **Speed round:** match words to pictures for 60 seconds and beat your best score.
- **Word list:** search every word and sentence in Murut or English, see how well you know each word, and read a short guide to Murut spelling.
- **Progress in beads:** the word MURUT fills with gold as you finish lessons. The app also keeps a daily streak and points (XP).

It works without internet, needs no account, and keeps progress only on the phone.

## Not in this version

- Sound. No recordings exist yet.
- Words checked by a Temburong speaker. Spelling and meaning come from the sources below and may differ from Temburong speech.
- Reminders, leaderboards, and dark colours.

The bead pattern was drawn for this app. It is not a traditional Murut design.

## Build it

You need JDK 17 and the Android SDK (platform 36). The app runs on Android 8 and newer.

```
./gradlew assembleDebug
```

The APK appears in `app/build/outputs/apk/debug/`. On Windows, keep the project in a short folder path.

## Sources

- Words and sentences: [Borneo Dictionary](https://borneodictionary.com/lun-bawang/), the published Lun Bawang Bible, [longsemadoh.wordpress.com](https://longsemadoh.wordpress.com), and the [ABVD Lundayeh list](https://abvd.clld.org/austronesian/language.php/712) by Ricky Yakub Ganang and others (CC BY 4.0, spelling changed). Rights to these texts stay with their owners.
- Reading guide: C. J. Mortensen, [2021 thesis](https://scholarspace.manoa.hawaii.edu/handle/10125/75955).
- Fonts: Young Serif and Hanken Grotesk, SIL Open Font License. The licences are in `app/src/main/assets/licences`.
