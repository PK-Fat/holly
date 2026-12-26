<p align="center">
    <img alt="Holly" src="./meta/banner.png">
</p>

# Holly

Holly is a fork of the Android Dicio assistant
https://github.com/DicioTeam/dicio-android

Holly is love. Holly is life. Holly is all your dreams & desires. Holly is better than you.

_A production of The Ministry of Digital Affairs_

## Skills

### Holly's own

These skills only work in English for now.

- **Todoist**: adds tasks to Todoist, due dates included - _Add buy cat food tomorrow to Todoist_
- **calendar**: adds events to the calendars on your phone, and reads them back before saving - _On the Recovery calendar add the event dinner with Jenn on September 4th at 7 PM_
- **quick notes**: saves Markdown notes and lists to a folder you choose, such as an Obsidian vault - _Add a note with the following list: eggs, bacon, sausage_
- **cancel**: drops what you were saying, or lets you say it again - _Never mind_, _Start over_

### From Dicio

- **search**: looks up information on **DuckDuckGo** (and in the future more engines) - _Search for Dicio_
- **weather**: collects weather information from **OpenWeatherMap** - _What's the weather like?_
- **lyrics**: shows **Genius** lyrics for songs - _What's the song that goes we will we will rock you?_
- **open**: opens an app on your device - _Open NewPipe_
- **calculator**: evaluates basic calculations - _What is four thousand and two times three minus a million divided by three hundred?_
- **telephone**: view and call contacts - _Call Tom_
- **timer**: set, query and cancel timers - _Set a timer for five minutes_
- **current time**: query current time - _What time is it?_
- **navigation**: opens the navigation app at the requested position - _Take me to New York, fifteenth avenue_
- **jokes**: tells you a joke - _Tell me a joke_
- **media**: play, pause, previous, next song
- **translation**: translate from/to any language with **Lingva** - _How do I say Football in German?_
- **wake word control**: turn on/off the wakeword - _Stop listening_
- **notifications**: reads all notifications currently in the status bar - _What are my notifications?_
- **flashlight**: turn on/off the phone flashlight - _Turn on the flashlight_

Holly is **multilanguage** like Dicio: Czech, Dutch, English, French, German, Greek, Italian, Polish, Russian, Slovenian, Spanish, Swedish, Turkish and Ukrainian.

## Speech to text

Holly uses [Vosk](https://github.com/alphacep/vosk-api/) as its speech to text (`STT`) engine, so your voice is understood **on your device** and never sent anywhere. In order to be able to run on every phone small models are employed, weighing `~50MB`. The download from [here](https://alphacephei.com/vosk/models) starts automatically whenever needed, so the app language can be changed seamlessly.

## Wake word

Holly uses [OpenWakeWord](https://github.com/dscripka/openWakeWord) for wake word support. A _Hey Holly_ model is not trained yet, so out of the box she still answers to Dicio's _Hey Dicio_.

If you would like to use a different keyword, you can download other `.tflite` models from [OpenWakeWord](https://github.com/dscripka/openWakeWord/releases/tag/v0.5.1) or from [this collection](https://github.com/fwartner/home-assistant-wakewords-collection). Then head to `Settings > Input and output methods > Import custom wake word` and select the `.tflite` model you downloaded.

## Building

Open the project in Android Studio and run it. For the Todoist skill, first add your Todoist API token (in Todoist, under `Settings > Integrations > Developer`) to `local.properties`:

```properties
todoist.token=YOUR_TOKEN
```

> [!WARNING]
> The token is built into the APK. Never share an APK that was built with your token.

The calendars that Holly may write to are listed in [`HollyCalendars.kt`](app/src/main/kotlin/org/stypox/dicio/skills/calendar/HollyCalendars.kt).

## Credits

Holly would not exist without [Dicio](https://github.com/DicioTeam/dicio-android), made by [Stypox](https://github.com/Stypox) and contributors from around the world. She also relies on their [`dicio-sentences-compiler`](https://github.com/Stypox/dicio-sentences-compiler) and [`dicio-numbers`](https://github.com/Stypox/dicio-numbers) libraries. If you want to contribute new languages or general improvements, consider contributing them to Dicio, so that everyone benefits.

Titles use [Caprasimo](https://github.com/docrepair-fonts/caprasimo-fonts), licensed under the [SIL Open Font License](app/src/main/assets/Caprasimo-font-license.txt).

## License

Holly is free and open source, licensed under the [GNU GPLv3](LICENSE), just like Dicio.
