# Latawiec

**Latawiec** (Polish for *kite*) — native mobile apps flown from a Python backend.

A kite flies in the sky, but the string stays in your hand. Latawiec works the same way:
screens are written in Python on your server, and a thin native shell on the phone renders
them natively with [DivKit](https://divkit.tech). Change the Python, and the app changes —
no app release, no Kotlin, no Swift.

```python
import latawiec as lt

app = lt.Latawiec()


@app.screen("home")
def home() -> lt.Component:
    return lt.Column(
        lt.Text("Hello from the server", size=24),
        lt.Button("Open checkout", on_tap=lt.Navigate("checkout")),
    )
```

`app` is a regular ASGI/FastAPI app — `uvicorn main:app` serves the rendered screen at
`/screens/home`.

![Saving the Python file live-reloads the screen on the phone](docs/hot-reload.gif)

*The dev loop: save the Python file, `uvicorn --reload` restarts the server, the shell
reconnects over WebSocket and renders the fresh screen — no rebuild, no reinstall. The
bottom bar is native (`BottomNavigationView` / `UITabBarController`), declared from
Python too.*

## See all of it at once

`examples/showcase.py` walks through the components, what a tap can do, live
screens and pagination, the device — camera, location, map, video — and the
store, with each screen saying what it is showing. (Auth, push and deep links
have examples of their own, since each needs a server set up for it.) Install
the shell from [Releases](https://github.com/krszozda/latawiec/releases), run

```sh
cd sdk-python && uv run uvicorn examples.showcase:app --host 0.0.0.0 --port 8010 --reload
```

set `BASE` at the top of that file to this machine's address as the phone sees
it, and point the shell at the same address. It is one readable file, and
reading it is the fastest way to learn what the framework can do.

## Status

Young but real, built in public. Working today, on both shells, from one Python file:

- 22 components with a styling layer, native bottom bars, and routed screens —
  `@app.screen("product/{id}")` receives `ctx.params`, builders may be `async`
- Device context on every request: `ctx.locale`, `ctx.platform`, `ctx.timezone`,
  `ctx.app_version` — i18n is a plain `if` in your Python
- Auth end to end: `@app.auth` returns your user object, guarded screens answer
  401/4401, the shells keep the bearer token encrypted (Keystore / Keychain) and
  fall back to your login screen; `SignOut()` drops the token and the screen
  cache together, and so does every token grant or rejection — a shared phone
  never shows the previous user's cached screens
- A production mode: `Latawiec(dev=False, version=...)` switches phones from the
  live-reload socket to GET with a versioned disk cache — screens render instantly
  from the last-known copy, offline included, and a version bump drops every
  cached screen on the phones' next fetch
- Error and loading states, back stacks that keep screen state, and
  [a shipping guide](docs/shipping.md) that takes a branded shell to Play and
  App Store Connect
- Deep links: `latawiec://product/42` (or your own scheme) opens that screen,
  selecting its tab or pushing it onto the stack; for https App Links /
  Universal Links the server itself serves both `/.well-known` ownership
  files from one `AppLinks(...)` declaration
- System actions from the DSL: `Share`, `OpenUrl`, `CopyToClipboard`, `Haptic` —
  and one tap can run several: `on_tap=(Haptic("success"), Submit(...))`
- Push notifications: `@app.device` collects tokens (APNs / FCM), your push's
  `screen` key opens that screen on tap like a deep link
- Live screens in production: `@app.screen("chat", live=True)` + `app.refresh("chat")`
  pushes a fresh render to every phone showing it — call it fast and that is
  streaming (`examples/chat.py`); `refresh=30` is the cheap polling variant.
  A refresh reaches only the phones connected to the instance it runs on, so
  live screens want a single instance, or a bus that refreshes every one of
  them — see [deploying live screens](docs/shipping.md#deploying-live-screens)
- Branded chrome: `Theme(accent="#6C8CFF", background="#07090D", bar="#10151C")`
  paints the window behind every screen and both shells' bars; status-bar
  icons and unselected tabs turn light or dark to match. iOS keeps its
  navigation bar off root screens and shows only a back chevron on pushed ones
- Animations in `Style`: `appear=Fade()` / `Slide()` / `Grow()`, `disappear`,
  `move=N` for layout shifts — they fire on live refreshes too, so streamed
  content glides in instead of popping
- Photo uploads: `ImagePicker("photo")` opens the system gallery and
  `ImagePicker("photo", source="camera")` the camera, ships the result to your
  `@app.upload` handler, and previews whatever URL it returns — `Submit` then
  forwards it like any other variable
- Feed mechanics: `refreshable=True` gives a screen native pull-to-refresh,
  and a `LoadMore("page")` sentinel at the end of a `Gallery` turns a live
  screen into an infinite scroll
- Maps: `Map(52.2297, 21.0122, markers=(Marker(52.23, 21.01, "Here"),))` pans
  and zooms natively — MapKit on iOS, a tile view on Android — with no SDK and
  no API key; `tiles=` points both at your own raster tiles
- In-app purchases: `Purchase("pro.month", "grant")` runs the store's flow
  and hands your handler the receipt to verify — StoreKit on iOS, Play
  Billing on Android behind `-PwithBilling`
- Biometrics: `Unlock("pay", send=("amount",))` asks for the fingerprint, the
  face or the passcode and submits the action only once it passes — a gate in
  front of the tap, with the server-side check still yours to write
- Location: `RequestLocation("spot", then="search")` raises the system prompt
  on tap, puts `"lat,lon"` in the variable, and submits the action with it —
  no Google Play Services on Android, no extra weight on either shell

- Phones and tablets: iPhone, iPad and both orientations; on Android the
  screen stack survives a rotation with everything typed into it, and comes
  back by name after the system reclaims the process

What it lacks is mileage: no third-party apps in production yet.

## Why so small

The release APK is **2.9 MB**, kept under a 3 MB CI budget — against 17.3 MB for
Flutter and 33.5 MB for React Native in
[SWMansion's same-app comparison](https://swmansion.com/blog/we-built-the-same-app-in-flutter-and-react-native-here-s-what-we-found/)
(2026). The
shell is plain native views plus DivKit and an HTTP client: no bundled runtime, no
webview. And because screens are server-side Python, **features weigh zero** — an
app with 500 screens ships the same shell as an app with five.

## Components

Layout: `Column`, `Row`, `Stack` (overlap), `Gallery` (scrolling list), `Grid`,
`Pager` with `Indicator` dots, in-screen `Tabs`, `Separator`, `Spacer`.
Content: `Text`, `Image`, `GifImage`, `Video`, `Button`.
Forms: `TextInput`, `Switch`, `Select`, `Slider` —
each binds a screen variable that any component can read reactively with a DivKit
expression (`Text(Expression("Hello, @{name}!"))`), and `Submit` POSTs the values to
the server. Every other string is shown exactly as written, so a name, a review or
anything else your users typed is never read as an expression.

Every component takes `style=Style(...)` — padding, margin, width/height (dp, `"fill"`,
`"wrap"`), background, corner radius, border, alignment, alpha — with `Edges` for
per-side spacing:

```python
lt.Text(
    "Box kite — $29",
    size=20,
    weight="medium",
    style=lt.Style(padding=12, background="#F5F5F5", corner_radius=16),
)
```

## How it works

```text
Python DSL (sdk-python/)  →  DivKit JSON over HTTP/WebSocket  →  native shell (Android/iOS)
```

- **sdk-python/** — the `latawiec` package: component DSL built on
  [pydivkit](https://pypi.org/project/pydivkit/) and the FastAPI-based screen server.
- **shell-android/** — a thin, fully native Kotlin app: DivKit renders whatever the server
  sends onto a view stack with real transitions. No Flutter, no React Native, no webview.
- **shell-ios/** — the same, in Swift (UIKit + DivKit); screens push onto a real
  UINavigationController, so back is the system back.
- **docs/shipping.md** — how a branded build of either shell gets to the stores.
- **mcp** (the `latawiec[mcp]` extra) — an MCP server so coding agents can build and
  preview Latawiec apps; see "For coding agents" below.

## For coding agents

The DSL on one page is `latawiec.reference()`, in the package itself, so
`python -c "import latawiec; print(latawiec.reference())"` is what an agent reads before
writing its first screen — no extra, no server.

The `latawiec[mcp]` extra ships an MCP server (`latawiec-mcp`, stdio) that hands over the
same page (`reference`) and adds two tools of its own: list an app's screens, and render
any screen to its DivKit JSON without a server or a phone. Register it from `sdk-python/`:

```json
{ "mcpServers": { "latawiec": { "command": "uv", "args": ["run", "latawiec-mcp"] } } }
```

## Development

The Python side needs [uv](https://docs.astral.sh/uv/):

```sh
cd sdk-python
uv sync
uv run pytest
```

An app in dev mode also serves `/preview`: open `http://localhost:8000/preview` and the
browser draws its screens from the same payload the shells get, using DivKit's own web
build. Taps go as far as this server does — `Navigate` walks the flow, `Submit` posts to
the handler, and a sign-in that answers a `Grant` hands the page a token it carries from
then on, so guarded screens render too. A screen with parameters asks for them before it
is fetched. The actions that need a device (share, camera, biometrics, purchases) say so
in the log beside the screen, as do render errors.

It is a look, not a verdict: the shells render the same JSON with their own DivKit, so
what matters still gets checked on a device, and a `Map` or any other `DivCustom` appears
only there. One thing differs on purpose — a `live=True` screen is refetched every couple
of seconds instead of being pushed, because a browser cannot put this app's headers on a
WebSocket. The renderer itself comes from a CDN, pinned and checked against a hash, so
the first load needs network access. A deployed app serves no such page; a
production-mode app you are working on takes `preview=True`.

No Android toolchain? Grab `latawiec-shell.apk` from the
[latest release](https://github.com/krszozda/latawiec/releases/latest), install
it, and it asks for your server's URL on first start — that plus
`uvicorn examples.hello:app --host 0.0.0.0` is the whole setup.

The same release carries `latawiec-shell-ios-simulator.zip` for a Mac with Xcode, no
other toolchain needed. It has no server baked in and on a simulator falls back to the
Mac's loopback, so against the example above it needs nothing typed at all:

```sh
unzip latawiec-shell-ios-simulator.zip
open -a Simulator                                  # simctl acts on a booted one
xcrun simctl install booted LatawiecShell.app && xcrun simctl launch booted io.github.krszozda.latawiec.shell
# another address: SIMCTL_CHILD_LATAWIEC_SERVER_URL=http://127.0.0.1:8001 xcrun simctl launch ...
```

A simulator is as far as a download goes — a build for an actual iPhone has to be signed
for it — and at 15 MB it is the fat, unstripped kind, none of which reaches an app you
ship. [docs/shipping.md](docs/shipping.md) has both stories.

To build the shells yourself, start the example server and install the shell on a running
emulator (the shell's default server URL is the emulator's host loopback):

```sh
cd sdk-python && uv run uvicorn examples.hello:app --host 0.0.0.0 --reload
cd shell-android && ./gradlew installDebug   # physical device: add -PserverUrl=http://<mac-ip>:8000
```

The iOS shell needs [XcodeGen](https://github.com/yonaskolb/XcodeGen) once
(`brew install xcodegen`); the simulator reaches the same server on the Mac's loopback:

```sh
cd shell-ios && xcodegen generate && open LatawiecShell.xcodeproj   # run on a simulator
```

Edit `examples/hello.py` while both are running and the phone follows your saves.
The other examples each show one pillar: `catalog.py` (a routed product list),
`tabs.py` (the native bottom bar), `auth.py` (sign-in and guarded screens), and
`prod.py` (production mode with the offline cache). The shells' UI tests run
against four of them — see CLAUDE.md for the ports.

## License

Apache-2.0
