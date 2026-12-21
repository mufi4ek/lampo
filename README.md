# Лампо / Lampo

Неофіційний Android-застосунок для графіків відключень електроенергії. Android 8+, темна тема, збережені адреси та підчерги, локальний кеш і окремі мітки часу оновлення оператора та телефону.

Джерела: [outage-data-ua](https://github.com/uapowerguardkit/outage-data-ua) та серверний збирач на основі [Ukraine Energy Monitor](https://github.com/fastiuk/ukraine-energy-monitor). Доступність графіків і пошуку адрес залежить від оператора та налаштованого сервера. Графік не гарантує фактичної наявності світла.

APK: [Actions](https://github.com/mufi4ek/lampo/actions) → Build Android APK → Artifacts → Lampo-APK. Передрелізна розробка; роботу на реальному телефоні та сервері потрібно перевірити.

Веб-клієнт: [pwa/DEPLOY.md](pwa/DEPLOY.md) — окремий передрелізний PWA, потребує налаштованого HTTPS-проксі. Джерела Android та PWA перевіряються спільними тестовими даними.

**iOS:** наданий повний пакет build 130 є основою. `pwa/` — прототип, не встановлювати замість діючої PWA. Див. [handoff 153](pwa/legacy130/README.md).


## License

Proprietary, source available for viewing only. All rights reserved by mufidev (ЛампоСвіт). See [LICENSE](LICENSE). Third-party terms and mandatory legal rights remain applicable.
