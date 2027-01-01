# Tricklenet Planetary Press 🌍📰📻

`com.tricklenet.press` — a low-network, text-first "radio" for news, blogs, and podcasts, by **Gorky Abrol (Immortal Beggar)**.

Sister app to [Tricklenet Planetary Radio](https://github.com/ImmortalBeggar/tricklenet-planetary-radio), [Tricklenet Planetary TV](https://github.com/ImmortalBeggar/tricklenet-world-tv), and [TARDIS 4.0.6](https://github.com/ImmortalBeggar/tardis).

**v1.5.4 — Natural Android system voice, no more surprise voice changes:**

- **Android system voice by default** — Planetary Press no longer picks its own "best" voice in Auto mode and no longer overrides speech rate or pitch. It sets only the story's language on the system TTS engine and lets Android choose the default voice for that language, so playback matches what you configured in **Android Settings → Accessibility → Text-to-speech output**. This fixes the voice/gender changing by itself between stories, languages or engine updates.
- **Stable, opt-in voice pinning** — the Advanced voice panel now leads with **Android system voice (recommended)** and a shortcut to Android's Text-to-speech settings. Pinning an exact device voice for a shortlisted language is still available per language, stored by exact voice name, and falls back to the system default if that voice disappears. The old "Auto / Female / Male" override was removed because it caused unexpected gender switching.
- **System speed & pitch** — a **Use Android's speech rate & pitch** toggle (on by default) replaces the always-on app sliders; app-level speed and pitch appear only when you switch it off. Inter-sentence pause defaults to 0 ms so the engine keeps its natural pauses, and old 350 ms defaults are migrated automatically. The Doctor log records the actual voice, locale, network/offline status and whether prompts came from the system or a pinned override.

**v1.5.3 — Update checks, broadcast banner, GitHub star request:**

- **Update available system (parity with Planetary Radio)** — Planetary Press checks GitHub Releases quietly on launch and shows an **Update vX.Y.Z available** dialog when a newer release exists, with release notes, **Later**, and **Download & Install**. The signed release APK is downloaded to your public Downloads folder and Android's own package installer is opened; nothing installs silently. A manual **Check for updates** button lives in Settings → Updates, which also shows the installed version and build number and explains upgrade vs debug/release signing rules.
- **Broadcast message banner** — a dismissible banner fetched from the repo's `broadcast.json` (mirrors Tricklenet Planetary Radio) appears under the top bar with an optional action button, e.g. the GitHub star request.
- **Support the project** — Settings has a **Support the project** card asking for a ⭐ on GitHub and feedback; the current broadcast carries the message: “If you like my work, support it with a star ⭐ on GitHub — and I'd be even happier if you can help improve the project 😁. Your comments and direction help me stay motivated 🤔.”
- **Language shortlist race hardening** — settings saves and language-shortlist reconciliation are serialized against the latest stored shortlist, so rapid language toggles cannot race or lose a change.

**v1.5.2 — Advanced collapsible TTS voice settings (male / female / exact device voice per language):**

- **Advanced voice settings** — the Listening card in Settings now has a collapsible **Advanced voice settings** panel. Choose **Auto / Female / Male** voice type for every language, or pin an exact device TTS voice per shortlisted language from the list reported by your phone's speech engine (gender, locale, offline/network and quality shown). Offline voices always win over network voices; if a pinned voice is missing or a language is unsupported, Planetary Press falls back automatically and logs the chosen voice on the Doctor tab. Pitch and inter-sentence pause moved into the same panel; voice changes apply to the story that is currently playing.

**v1.5.1 — Strict language shortlist, source management, same-story grouping across providers:**

- **Languages now obey the shortlist strictly** — removing a language in Settings → Languages switches its built-in feeds off, drops its cached non-saved stories and queued items, hides its shows and episodes, and stops all future syncing. Adding a language switches its built-in feeds back on. Stale enabled flags from older builds are repaired on launch, and custom feeds you added yourself are never touched. Saved stories are kept.
- **Source management parity with Planetary Radio** — add a feed with its type (news/article or podcast) and language, remove a feed or podcast show from your shelf, restore removed built-in feeds with “Restore built-in catalog”, and keep full per-feed enable/disable, refresh and delete. Podcast show cards now carry a remove button, and the Library feed list respects the language shortlist.
- **Richer OPML import/export** — exported OPML now carries each feed's type, language, group and enabled state (via `tricklenetKind` / `tricklenetLang` / `tricklenetGroup` / `tricklenetEnabled`, plus standard `type="rss"` and group outlines). Import reads those back, recognises podcast/audio types and group outlines, restores removed feeds and dedupes by URL.
- **One entry per news item per language** — the same story reported by several providers is collapsed into a single Stations entry with a collapsible **“Also covered by N other providers”** bar listing the other outlets and their reports on demand. Grouping matches across different feeds by canonical link (tracking parameters stripped), identical headline, headline token similarity, or a character-bigram fallback for CJK/Thai and unspaced scripts. The primary report prefers unread, saved and illustrated stories; playing one report marks its duplicates as covered and keeps the queue to one item per story.

**v1.5.0 — World podcast shelf, podcast search, Share, offline downloads, queue manager, playback modes:**

- **World podcast shelf** — 60 podcast shows across 29 languages ship in the catalog (54 newly verified world shows from SBS, BBC, RFI, NHK, MBC, CBN, Sveriges Radio, Thyma, Asharq Al-Awsat and more). Every show in the library now appears in the Podcasts tab even before its episodes are cached — the old "only 2 podcasts show" bug is fixed. Tap a show to switch it on and fetch its episodes; off shows stay listed with an Off badge and episode counts.
- **Find podcasts (world-wide directory)** — search millions of shows by name or topic via the iTunes Search API (queries US, GB and the storefront for your selected language, deduplicated), then tap **Add** to put any show on your shelf and fetch its latest episodes. You can also paste any RSS feed URL directly; added shows go into the Podcasts group and play in the same queue as your news.
- **TARDIS-style Share** — share any story or episode with its title and link from Stations cards, the Reader toolbar, Now Playing and the Library.
- **Offline podcast downloads** — tap the download icon on any episode (Podcasts card, Reader, Now Playing) to save the audio into app storage with a live progress ring. Downloaded episodes play first from local storage even with no network. A new **Downloads** tab in Library lists every saved episode with size, duration, save time, Play offline / Open / Queue / Delete actions and total storage used.
- **Queue manager** — a queue sheet (from Now Playing, Library or the Now Playing desk) shows the live or persisted queue with numbered positions, the currently playing item, **move up/down**, **remove**, **clear queue** and tap-to-jump. Add to queue / Play next actions on cards and Now Playing persist the queue across restarts; adding while idle starts playback.
- **Music-player playback modes** — the shuffle button now cycles **Serial → Repeat one → Loop → Shuffle → Serial** without leaving the page (shown on Stations, Now Playing, the mini player, Library and the queue sheet, with a description of each mode). The choice is saved and honoured by automatic advance and Next/Previous.
- **Smarter article extraction** — readable-text extraction strips navigation, promos, related links, newsletter/subscription boilerplate and stop-word junk, keeps whole relevant paragraphs, and scores sentences by keyword relevance; podcast feed parsing only accepts audio enclosures.
- **134 bundled feeds across 45 languages** — 74 article stations + 60 podcast shows. Doctor now reports podcast count, downloads (count/files/MB), queue size and playback mode.

**v1.4.0 — World languages, Podcasts page, TARDIS-style paging, Stop and seeking:**

- **World languages** — 52-language registry with a **selectable shortlist** (Settings → Languages). The shortlist drives the language chips on Stations and Podcasts; switching on a newly added language also switches on its bundled world feeds from the catalog. TTS picks the story's language automatically and falls back to the device language (logged on Doctor) when the speech engine lacks voice data.
- **80 bundled feeds across 39 languages** — the original 44 (English, Hindi, Bangla, Punjabi incl. 6 podcasts) plus 36 verified BBC/world-language stations shipped disabled and enabled only when their language joins your shortlist.
- **Separate Podcasts page** — own bottom-nav tab with search (episodes, shows, hosts), language chips, show filter, **Play latest**, and episodes queued alongside news.
- **TARDIS-style lists** — Stations, Podcasts and Saved show 30 items at a time with "Showing X of Y" and **Show N more** instead of dumping everything.
- **Stop in the mini player** — plus a draggable mini progress bar.
- **Audio-player seeking for long reads** — drag the scrubber in Now Playing, Reader or the mini player to any sentence, or step **Back / Forward** by sentences (1 sentence for short pieces, 3 for long ones); podcasts step 10 seconds. Pausing and seeking moves the position without starting playback.
- **Playback hardening** — audio-focus noisy receiver (headphones unplugged pauses), wake lock while reading, Media3 network wake mode, foreground-service start guard, and `<queries>` for TTS engines on Android 11+.
- **Doctor upgrades** — notification-permission state, per-feed **Probe** buttons (and show-all 80 feeds), persistent logs restored after restart (`press_log.txt`), and diagnostics now include languages, podcast position and log file.

**v1.3.0 — Doctor tab:** a dedicated **Doctor / Debug** tab (between Library and Settings) with live diagnostics (app/build, device, network, data mode, thumbnail mode, feed/article counts, TTS engines, playback state), **Run diagnostics** (real feed fetch probe with timing and size), **Test voice** (speaks a sample without touching the playback queue), feed health with "recently resolved" tracking, a filterable recent-log viewer (All / Errors), **Copy report**, **Share report** and **Clear logs**. Logs cover app launch, seeding, sync, per-feed errors/recovery, thumbnails, reader extraction, TTS/voice selection, playback, cache clearing and settings changes. Also includes v1.2.1's pressed feedback, forced manual sync that works after cache clear, broader feed image extraction, and v1.2.0's offline story thumbnails (320 px WebP/JPEG, 30 MB LRU cache, protected saved stories, Off / Wi-Fi only / Always setting).

**v1.1.0 — TARDIS Planetary Press alignment:** 4-language catalog (EN/HI/BN/PA), smart search + random dispatch, rule-aware reader-mode full-article extraction with byte-savings telemetry, language-aware TTS voices with start watchdog, per-feed circuit breaker with fast-fail backoff, charset/bounded HTTP responses, and `.txt`/`.epub` exports for saved stories.

## What it is

Planetary Press is a lean-back text streamer: pick a station (a feed or a topic), press **Tune in**, and the app reads the latest stories aloud with your phone's built-in text-to-speech engine. Podcast feeds play in the same queue. It is designed for slow/unstable 2G-style links: small syncs, cached text, and no images in Nano mode.

## Features

- **Text radio playback** — reads RSS/Atom articles aloud with Android system TTS (offline when a voice pack is installed), with sentence-by-sentence progress, auto-advance, and audio-player controls: draggable scrubber, Back/Forward by sentence (1–3 sentences), rewind on Previous when more than 3 s in.
- **Podcasts in the same queue** — audio enclosures play via Media3 ExoPlayer with pause/next/previous/stop controls, 10-second rewind/forward stepping, and a draggable seek bar; plus a dedicated Podcasts shelf (60 bundled world shows across 29 languages), world-wide podcast search and RSS add, offline episode downloads and Play latest.
- **World languages** — 52-language registry, selectable shortlist in Settings, language chips on Stations/Podcasts, and automatic TTS language per story with the Android system default voice and safe fallback.
- **Low-network first** — conditional HTTP fetches (`ETag` / `If-Modified-Since` → 304), small timeouts, per-feed backoff, stale-while-revalidate (cached stories show instantly), Nano data mode (small sync).
- **Offline story thumbnails** — optional small (max 320 px) cached images per story and in the reader masthead; Off / Wi-Fi only (default) / Always, 30 MB LRU cache, saved stories always protected.
- **Doctor / Debug tab** — diagnostics, feed/network/TTS/cache info, feed probe, voice test, feed health with recently-resolved tracking, error-filterable recent logs, copy/share report, clear logs.
- **Offline reading** — fetched article text is stored locally; cached stories can be listened to/read with no signal.
- **Guaranteed starter catalog** — bundled `feeds_preload.json` with 134 feeds across 45 languages (74 article stations including 36 verified world-language stations that ship off and auto-enable with your language shortlist, plus 60 podcast shows across 29 languages), with "Restore built-in catalog" and world-wide podcast search by name or RSS URL.
- **Language-aware reading** — picks an installed TTS voice for the story's language with a 4.5 s start watchdog, a missing-voice fallback to the device language, tag/headline search and random dispatch in Stations.
- **Stop anywhere** — Stop in the mini player and Now Playing desk fully ends playback and removes the notification.
- **TARDIS-style paging** — every long list (Stations, Podcasts, Saved) reveals 30 items at a time with a "Show N more" footer.
- **Reader mode** — on-demand full-article extraction (article/main/selector rules, boilerplate stripping, bytes saved and read-time telemetry), cached for offline listening.
- **Offline exports & sharing** — share any story with its title and link, and export saved stories as `.txt` or `.epub`.
- **Queue & playback modes** — queue sheet with reorder/remove/jump/clear, Add to queue and Play next, and Serial / Repeat one / Loop / Shuffle modes cycled from the shuffle control.
- **Your own feeds** — add a feed URL, import/export OPML, share a link from your browser to Planetary Press.
- **Feed health** — last sync, last error, enable/disable, refresh per feed, remove; OPML import/export with type, language, group and enabled state.
- **Same-story grouping** — duplicate reports of one news item across providers collapse into one entry per language with an expandable list of other providers.
- **Saved stories** — bookmark items for later (kept when clearing cache).
- **Looks good** — Dark / AMOLED / Light themes, editorial type, Now Playing desk with transcript.

## Data modes

- **Nano (2G)**: smallest sync (12 stories per feed, single attempt), best for 2G/unstable links.
- **Lean** (default): 20 stories per feed, 2 attempts, moderate parallelism.
- **Wi-Fi rich**: 40 stories per feed, 2 attempts, fuller sync.
- Images are controlled separately by **Settings → Story thumbnails** (Off / Wi-Fi only / Always); the default is Wi-Fi only.

## Build

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Release signing reads `keystore.properties` (gitignored). Example:

```properties
storeFile=keystore/press-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

On-device (AntiGem/Termux): `adev './gradlew :app:assembleRelease --console=plain'`.

## Privacy

No accounts, no analytics, no telemetry. Feed requests go directly to the feed/podcast hosts you choose. Text-to-speech uses the Android TTS engine on your device.

## Credits

- **Android app:** Gorky Abrol (Immortal Beggar)
- **Inspiration:** Tricklenet Planetary Radio / TERA-style lean-back listening
- **Libraries:** AndroidX/Jetpack Compose, Media3, OkHttp

## License

MIT License. See [LICENSE](LICENSE).
