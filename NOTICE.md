# Thanks and licences

1-key's own code is by Aakash Sharma, under the GPL-3.0. It includes or uses the work below. The full texts are in the [licences](licences) folder.

## Data in the app

| Work | Used for | Licence |
| --- | --- | --- |
| [Noto Emoji](https://github.com/googlefonts/noto-emoji) by Google | Emoji pictures, resized and packed | SIL Open Font Licence 1.1 |
| [Figtree](https://github.com/erikdkennedy/figtree) by the Figtree Project Authors | Typeface, as four fixed weights | SIL Open Font Licence 1.1 |
| [wordfreq 3.1.1](https://github.com/rspeer/wordfreq) by Robyn Speer and contributors | Word lists in `assets/dict` | CC BY-SA 4.0 |
| [Wikipedia](https://dumps.wikimedia.org) in Korean, Marathi, Nepali, Gujarati, Punjabi, Telugu, Kannada and Malayalam, by its contributors | Word counts in `assets/dict` | CC BY-SA 4.0 |
| [Tatoeba](https://tatoeba.org) sentences in 39 languages, by their contributors | Counts of word pairs in `assets/pairs` | CC BY 2.0 |
| [pypinyin](https://github.com/mozillazg/python-pinyin) by mozillazg | Chinese readings | MIT |
| [UniDic](https://clrd.ninjal.ac.jp/unidic/) by the UniDic Consortium, through [fugashi](https://github.com/polm/fugashi) and [unidic-lite](https://github.com/polm/unidic-lite) by Paul O'Leary McCann | Japanese readings | BSD 3-Clause, MIT |
| [Unicode CLDR and emoji data](https://cldr.unicode.org) by Unicode, Inc. | Emoji names and order | Unicode Licence V3 |

The word lists in `assets/dict` were made from wordfreq and Wikipedia by shortening, filtering, cleaning, writing Hindi in English letters and adding readings. They are shared under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). wordfreq thanks the [sources of its data](https://github.com/rspeer/wordfreq/blob/master/NOTICE.md).

## Code in the app

| Work | Used for | Licence |
| --- | --- | --- |
| [Harper](https://github.com/Automattic/harper) by Automattic and contributors | English grammar | Apache-2.0 |
| [bergamot-sys](https://github.com/DavidVentura/bergamot-sys), [Bergamot](https://github.com/browsermt/bergamot-translator) and [Marian](https://github.com/marian-nmt/marian-dev), with their parts such as SentencePiece, ruy, intgemm and PCRE2 | Private translation | MPL-2.0, MIT, Apache-2.0, BSD |
| [TinyASR](https://github.com/dkaraush/tinyasr) by dkaraush | Private voice typing. Its source is in `vendor/tinyasr`, with a shortened `Cargo.toml` | Apache-2.0 |
| [AndroidX and Jetpack Compose](https://developer.android.com/jetpack/androidx) by The Android Open Source Project | Settings and lists | Apache-2.0 |
| [Kotlin](https://kotlinlang.org) by JetBrains | Language library | Apache-2.0 |

Every Rust library, with its licence, is listed in [licences/rust-libraries.md](licences/rust-libraries.md).

## Downloaded only when you ask

| Work | Used for | Licence |
| --- | --- | --- |
| [Firefox Translations models](https://github.com/mozilla/firefox-translations-models) by Mozilla | Private translation | MPL-2.0 |
| [TinyASR models](https://github.com/dkaraush/tinyasr) by dkaraush, trained mainly on YODAS (CC BY 3.0) | Private voice typing | Apache-2.0 |
| [Silero VAD](https://github.com/snakers4/silero-vad) by the Silero Team | Finding speech | MIT |

GitHub, X, Proton, DeepL, Google, Microsoft and DuckDuckGo are names of their owners. 1-key is independent and is not endorsed by them.
