CyberCraft Custom Resource Pack (Minecraft 1.21.4 - 1.21.11)
=============================================================
File: cybercraft-pack.zip
SHA1: e3f4f1c42f3d153adc909a9a0f396c0cd9b8d440
Custom models: 36 textures (Hand of God, Elemental SMP, Unstable SMP)

Option 1 (Automatic Server Push via Host / MC-Packs / GitHub Release):
  Upload cybercraft-pack.zip to any direct HTTPS host (e.g. https://mc-packs.net or GitHub Releases)
  and run in-game/console:
    /cyberpack seturl <direct-zip-url> e3f4f1c42f3d153adc909a9a0f396c0cd9b8d440
  Or edit plugins/CyberBootstrap/config.yml (`resource-pack.url`) or server.properties.

Option 2 (VPS / Dedicated Multi-Port Host - Built-in HTTP Server):
  In plugins/CyberBootstrap/config.yml set:
    resource-pack.built-in-http.enabled: true
    resource-pack.built-in-http.port: 31605   (forward this TCP port)
    resource-pack.built-in-http.public-host: "play.yourdomain.com"
  Then run /cyberpack reload (or restart). Players are prompted automatically on join!

Option 3 (Local / Offline Player Install):
  Copy cybercraft-pack.zip into your .minecraft/resourcepacks/ folder and enable it in Options.
