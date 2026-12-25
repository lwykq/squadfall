<p align="center">
  <img src="src/main/resources/assets/squadlobby/icon.png" width="128" alt="Squadfall icon">
</p>

<h1 align="center">Squadfall</h1>

<p align="center">A lobby for you and your friends, instead of the Minecraft main menu.<br>by lwykq</p>

<p align="center">New versions and other stuff I make: <a href="https://t.me/lwykqs">t.me/lwykqs</a></p>

![The Squadfall lobby](screenshots/lobby.jpg)

This is a mod for Minecraft Java. You open the game and you're standing in a lobby, with your friends next to you. When everyone in the squad has hit READY, it counts down from 4 and you all join the same server.

It's free and works with Minecraft 1.20 to 26.4.1. Read [what it sends and changes](#read-this-before-you-install-it) first, it's important.

If you like it, give it a star at the top of this page. That helps other people find it.

Here's what it looks like (43 seconds, with sound, the names and servers in it are made up):

https://github.com/user-attachments/assets/cb0687b7-26aa-4dbd-bd46-c436d64382cd

## Install

Rather watch it? This shows every step on Windows in 48 seconds:

https://github.com/user-attachments/assets/0c419320-3628-439b-9723-c7433ad647dd

1. Get Fabric, that's what loads the mod: [fabricmc.net/use/installer](https://fabricmc.net/use/installer/). Open it, pick your Minecraft version and press Install. Already have Fabric? Skip this.
2. Download Squadfall for the same Minecraft version:

| Your Minecraft | Click to download |
|---|---|
| 26.4, 26.4.1 | [squadfall-mc26.4.1-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc26.4.1-2.3.1.jar) |
| 26.3 | [squadfall-mc26.3-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc26.3-2.3.1.jar) |
| 26.2 | [squadfall-mc26.2-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc26.2-2.3.1.jar) |
| 26.1, 26.1.1, 26.1.2 | [squadfall-mc26.1.2-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc26.1.2-2.3.1.jar) |
| 1.21.11 | [squadfall-mc1.21.11-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.21.11-2.3.1.jar) |
| 1.21.9, 1.21.10 | [squadfall-mc1.21.10-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.21.10-2.3.1.jar) |
| 1.21.6, 1.21.7, 1.21.8 | [squadfall-mc1.21.8-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.21.8-2.3.1.jar) |
| 1.21.5 | [squadfall-mc1.21.5-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.21.5-2.3.1.jar) |
| 1.21.2, 1.21.3, 1.21.4 | [squadfall-mc1.21.4-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.21.4-2.3.1.jar) |
| 1.21, 1.21.1 | [squadfall-mc1.21.1-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.21.1-2.3.1.jar) |
| 1.20.5, 1.20.6 | [squadfall-mc1.20.6-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.20.6-2.3.1.jar) |
| 1.20.3, 1.20.4 | [squadfall-mc1.20.4-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.20.4-2.3.1.jar) |
| 1.20.2 | [squadfall-mc1.20.2-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.20.2-2.3.1.jar) |
| 1.20, 1.20.1 | [squadfall-mc1.20.1-2.3.1.jar](https://github.com/lwykq/squadfall/releases/download/v2.3.1/squadfall-mc1.20.1-2.3.1.jar) |

3. Put the file in your `mods` folder. On Windows, press Win+R, type `%appdata%\.minecraft` and press Enter. No `mods` folder in there? Make one.
4. In the Minecraft launcher, pick the Fabric one next to the Play button and start it. You're in the lobby.

You don't need Fabric API. If there's an older `squadfall-` or `squadlobby-` file in the folder, delete it. Your friends need the mod too, the server doesn't.

**No lobby?** Some launchers show their own menu. Click the small **SQUADFALL LOBBY** button at the bottom left, it remembers that.

**Want the normal menu back?** Click **Classic** at the bottom left. **BACK TO SQUADFALL** at the top left brings you back.

**Game doesn't start?** Update Fabric with the installer from step 1. Minecraft 26 needs Fabric Loader 0.18.4 or newer, the older ones 0.16.14. The normal launcher brings its own Java. If you use another one, it's Java 25 for Minecraft 26, 21 for 1.20.5 to 1.21.11 and 17 for anything older.

I started and tried every version on Windows. Mac and Linux should work too, but they aren't tested yet.

There are chat commands too. Type `/sf` in a game to see them. They stay in the mod, the server doesn't get them.

## Squads

Up to 8 people fit in a squad. Give your friends the 6 character code or invite them by name. If you turn on "Public squad", friends can join without asking you first.

The leader picks where you go. That can be any server from your normal Multiplayer list. It can also be one of the leader's singleplayer worlds, but then only people on the same Wi-Fi or network can get in.

Already in a game? Press Esc. There's a READY UP button for the next one, once your squad has picked something.

You can also chat, send private messages, and mute or block people.

![Picking a server for the squad](screenshots/modes.jpg)

## Skins and emotes

There are 28 outfits. They get painted over your own skin, so your face and hair stay. Your own skin files work too. On top of that there are 14 hats, 9 things for your back and 46 emotes.

If someone in your squad is doing a looping dance and you start the same one, you join in on the same beat.

![The locker with outfits](screenshots/locker.jpg)

## Levels and the shop

The pass has 100 levels and it's free. You get XP and coins for playing, for challenges and from one spin a day. You spend the coins in the item shop, which changes every day. There's nothing to buy with real money.

| ![The free pass](screenshots/pass.jpg) | ![The item shop](screenshots/shop.jpg) |
|---|---|

## Themes

The lobby has 14 themes, and each one has its own music. On AUTO it follows the date, so you get Halloween in October and Christmas in December. Five of them unlock as you level up.

![Picking a theme](screenshots/themes.jpg)

## Read this before you install it

The most important things:

- It connects to public message relays when the game starts, and you can't turn that off. If you don't want that, don't use the mod.
- Chat, private messages and your status are **not private**. Don't send passwords, addresses or anything else personal.
- When you equip an outfit or skin, it changes the skin on your real Minecraft account.
- I have admin tools that work on everyone who uses the mod. One of them takes you out of the game you're in.

And here's all of it.

### The relays

Squadfall has no server of its own. Everything goes through free public MQTT relays that anyone can connect to. The mod keeps two connected and has a third as backup:

- `broker.emqx.io`
- `broker.hivemq.com`
- `test.mosquitto.org`

They're run by other people, not by me. Whoever runs them can see your IP address.

### What gets sent

To your squad, every 2 seconds, even when you're alone in it:

- your Minecraft name and account id
- if you're ready, away or in a game
- the address of the server you're on
- your emote, level and colours

Your squad chat, reactions, lobby skin and the squad settings go the same way.

As your status, about every 12 seconds:

- your name, what you're doing and the server you're on
- the server you play on most
- your level, XP this week, hours played, number of games and badges
- your profile card, with the bio you wrote
- your squad code, if the squad is public

Your last status stays stored on the relays. There's no friend request for this either. Anyone with the mod who adds your name can see your status. In your profile, under ABOUT & PRIVACY, you can hide your server, your most played server, your level, or that you're online at all. Your squad and people you invite still get the server address.

Private messages, invites and gifts go to the other person's inbox on the relay. If they're offline, up to 20 of your messages wait there until they've got them. Gifts wait there too.

If you open one of your worlds for the squad, the address of your PC in your home network gets sent as well.

### Why it isn't private

It's all scrambled, but the keys can be worked out. The key for your squad comes from the squad code, so anyone with the code can read along. The key for your status and messages comes from your Minecraft account id, and anyone can look that up. Someone who knows how the mod works could read your messages, or write to you and pretend to be a friend.

### Mojang

- Names are looked up at `api.mojang.com` or `api.minecraftservices.com`.
- Skins are loaded from `sessionserver.mojang.com` and `textures.minecraft.net`.
- When you equip a skin or outfit, or wear a saved loadout, it's uploaded to your Minecraft account through `api.minecraftservices.com`. That uses the login your game already has. The login goes to Minecraft's own service and nowhere else.

The lobby also pings the servers in your Multiplayer list, like the normal Multiplayer screen.

### Admin tools

I own the mod, and I can make other people admins. Admins can do this to anyone who uses Squadfall:

- give levels, coins and items
- reset your look or your locker (that takes away your shop items)
- show you a message
- take you out of the world or server you're in

Only I can ban someone from squads, friends and messages, and add or remove admins.

You get a notification when any of this happens to you. If you're offline, most commands wait until the next time you play, for up to 30 days. Your game also tells the admin what was done. The names and account ids of admins and banned players are sent to every copy of the mod.

Admins can't open your files or run programs on your PC.

### On your own PC

Your level, coins, settings and up to 600 messages are in the `squadlobby` folder in your Minecraft folder. They're not encrypted.

## More from me

[Maximus](https://github.com/lwykq/maximus) is a little emperor penguin who sits on your screen and does stuff on your PC.

## Build it from the source

You need JDK 25.

```
gradlew build
```

On Mac and Linux it's `sh gradlew build`. The file ends up in `build/libs`. For another Minecraft version, add it like this:

```
gradlew build -Pminecraft_version=26.2
```

To test a squad alone, run `gradlew runClient` and `gradlew runClient2` at the same time.

## Rights

All rights reserved. The source is on GitHub so you can see how it works. Ask me first if you want to copy it, change it or upload it somewhere.

Squadfall isn't an official Minecraft product. It's not approved by or connected to Mojang, Microsoft or Epic Games.
