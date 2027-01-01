# PhonePal 0.2 client preview

Fabric client source for Minecraft Java 1.21.11. Build with the included GitHub Actions workflow or Java 21 and Gradle. The installable JAR has not been built or tested in Minecraft here.

## Build and connect
1. Upload the contents of this folder to a GitHub repository, including .github.
2. Run Build PhonePal in Actions and download the phonepal-jar artifact from a successful run.
3. Extract the artifact and put the non-sources JAR and Fabric API in the Minecraft mods folder.
4. Open PhonePal from the title screen or press O in a world.
5. In Settings, enter the HTTPS address of the matching PhonePal 0.2 Worker and click Connect.
6. Each player must connect once before another player can send a friend request. Add friends from Home, accept requests under Requests, and open DMs to chat.
7. For an Ely.by head, enter the Ely username in Settings and save preferences. Otherwise the client tries the Mojang skin and falls back to a default head.

## Limitations
Names are self-asserted. Account sign-up and sign-in are not implemented. Anyone can claim a name. Do not use this preview for private conversations or a public release. It has not been compiled or tested in game. Skin downloads depend on external services. The client displays heads in PhonePal, and does not replace in-world player models.