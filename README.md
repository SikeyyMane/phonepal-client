# PhonePal 0.4 client preview

The Worker address is built in: https://phonepal-server.lusiferfusiongamer.workers.dev

## Build and use
1. Upload this folder's contents to the client GitHub repository, including .github.
2. Run Build PhonePal in Actions. Download phonepal-jar from the successful run.
3. Extract the artifact. Install the non-sources JAR and Fabric API in the Minecraft 1.21.11 mods folder.
4. Open PhonePal. The client connects automatically. Each player must connect once before another can send a friend request.
5. Use Home to add a player, Requests to accept, and DMs to chat. Set an optional Ely.by username under Settings > Skin.

The server repository must deploy the matching PhonePal Worker with Durable Objects. The client shows connection details under Settings > Server.

## Limitations
Player names are unverified. This preview has no account sign-in and is unsuitable for private chats or public release. It has not been compiled or tested in Minecraft in this workspace.