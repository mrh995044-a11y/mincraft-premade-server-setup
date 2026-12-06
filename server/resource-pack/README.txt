CyberCraft Custom Resource Pack (Minecraft 1.21.4 - 1.21.11)
=============================================================
File: cybercraft-pack.zip
SHA1: 72f769cc48b04d966cb2880d50f22e36509c405c
Custom models: 36 32x32 animated GUI icons + 36 full 3D models (216 zip entries)

Option 1 (Automatic Server Push via Host / MC-Packs / GitHub Release):
  Upload cybercraft-pack.zip to any direct HTTPS host (e.g. https://mc-packs.net or GitHub Releases)
  and run in-game/console:
    /cyberpack seturl <direct-zip-url> 72f769cc48b04d966cb2880d50f22e36509c405c
  Or edit plugins/CyberBootstrap/config.yml (`resource-pack.url`) or server.properties.

Option 2 (VPS / Dedicated Multi-Port Host - Built-in HTTP Server):
  In plugins/CyberBootstrap/config.yml set:
    resource-pack.built-in-http.enabled: true
    resource-pack.built-in-http.port: 31605   (forward this TCP port)
    resource-pack.built-in-http.public-host: "play.yourdomain.com"
  Then run /cyberpack reload (or restart). Players are prompted automatically on join!

Option 3 (Local / Offline Player Install):
  Copy cybercraft-pack.zip into your .minecraft/resourcepacks/ folder and enable it in Options.
