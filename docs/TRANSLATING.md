# Translating FreiStil

This guide is for people who translate the app and its store texts. The app has no translations yet. Every text is in English, in `app/src/main/res/values/strings.xml`.

## Add a language

1. Copy `app/src/main/res/values/strings.xml` to `app/src/main/res/values-<code>/strings.xml`. Use the language code, for example `values-de` or `values-pt-rBR`.
2. Translate the text inside each `<string>`, `<plurals>` and `<item>`.
3. Leave out every entry that has `translatable="false"`. It must stay the same in all languages.
4. Keep the placeholders: `%1$s` (text), `%1$d` (number) and `%2$s` (text). Keep their order and their count. You may change the order with the number, for example `%2$s` before `%1$s`.
5. Plurals need every quantity that the language uses. English uses `one` and `other`. Other languages can need `zero`, `two`, `few` or `many` too. Unused quantities fail the lint check.
6. Keep the XML comments as they are. They explain the text for translators.

## Store texts

The store texts are in `fastlane/metadata/android/en-US/`: `title.txt`, `short_description.txt` and `full_description.txt`. To add a language, copy that folder to a sibling folder with the locale name, for example `fastlane/metadata/android/de-DE/`, and translate the three files.

## Check your work

- Run the lint check. The build fails when a language misses a string, has a string that English does not have, misses a plural quantity, or has a placeholder that does not match the English text.
- Debug builds have two test languages, `en-XA` (English, accented) and `ar-XB` (Arabic, right to left). To pick one, turn on Developer options, then pick English (XA) or Arabic (XB) under System, Languages. `en-XA` shows accented text in brackets that is longer than English. Text that is still English has no accents and no brackets. `ar-XB` shows the layout from right to left. Check that no text is cut off and that the back arrows point the right way.
- The pseudo-locales show only in debug builds. Release builds do not have them.
