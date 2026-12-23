# Perch Gate 1.3

A private viewer for one Android camera. No Tailscale required for this website. Keep the local Perch PIN separate from your web PIN. Obtain the society's authorization and follow local notice, consent and retention rules. Aim at the gate only. The detector logs crossings without identifying people or recording audio.

## Put the site online

Use a new project and a dedicated Upstash Redis database. Vercel serves the website and its API. Upstash carries short-lived data between the phone and browser. Review quotas and set cost alerts before use. Idle sync alone makes roughly 8,640 Vercel requests and 25,920 Redis commands per day. Viewing increases usage and bandwidth. This can exceed free plans.

1. Create a Redis database at https://console.upstash.com and copy its HTTPS REST URL and read/write REST token. Do not use the read-only token, Redis protocol address or password.
2. On a Mac or Linux computer with Node.js 22+ and npm, unzip the website package. In Terminal open that folder and run `bash deploy.sh`. It uses the Vercel CLI, prompts for login if needed, links a new project, generates your private viewer PIN and camera secret and sets production variables. Keep both values in a password manager. Run this script once for a new project. For updates use `cd site && npx vercel deploy --prod`. The script requires your Vercel session and has not been tested against your account.
3. Alternatively, import the site directory into Vercel as an Other project with no build command. Set production variables VIEW_PIN (8–16 random digits), CAMERA_SECRET (48 random hexadecimal characters), UPSTASH_REDIS_REST_URL (no trailing slash) and UPSTASH_REDIS_REST_TOKEN. Redeploy after changes. Never put these values in public files. Use the stable production HTTPS address. Production must allow the Android client to reach /api/gate without Vercel team login. Keep previews protected.
4. Enter your PIN at the production address. Seeing Camera offline before the phone is paired is expected. Sessions expire after an hour. The API limits login attempts per IP and globally in ten-minute windows. To revoke sessions change VIEW_PIN and redeploy. Retire old deployments that still have access to the database.

## Connect the OnePlus

1. Save important recordings before changing apps. The included ARM Android APK uses a new signing key. It cannot update an existing Perch installation signed with another key. Uninstalling clears local footage. For an in-place update build with the original signing key.
2. Open Perch on the phone. From the start screen select Gate camera · Online settings. Enable online viewing, paste the exact production address and CAMERA_SECRET and choose 30, 45 or 60 minutes. Save, then select Use this phone as the camera. Grant camera and notification permissions, allow unrestricted battery use and keep the phone cool. Keep recording enabled, set the pause to zero, and start with 720p at 15 fps. Allow about 2 GB of available space. Leave the original Tailscale option off unless you need it. The original local HTTP viewer is still active on trusted Wi-Fi.
3. Mount the phone securely. For someone entering toward the bottom of the picture choose Down. The line is measured from the top for Down/Up or left for Right/Left. The span is measured left-to-right on a horizontal line or top-to-bottom on a vertical one. At 60%, 10%, 90%, Down, the yellow line spans the centre 80% of the picture, 60% down. Position it where feet are visible on either side. Stop the camera to change settings, then restart it.
4. Open the website over cellular data. Allow up to 20 seconds to wake the preview. The live preview is refreshed stills, roughly one per second depending on connectivity. Tap an entry or release the timeline slider to load an MP4 around that time. It requests three seconds either side, with possible extra keyframe lead-in. For an entry that just happened, wait several seconds for the rest to be recorded. Requests above 3 MB fail, so use 720p or lower. One pending request is supported at a time. All times display in the viewer's timezone. Use automatic device time.

## Check before relying on it

Walk in and out separately, then in pairs. Confirm entries correspond to inward crossings and open the right clips. Recheck at night. The model can miss or double count people, especially in crowds or when feet are hidden. An entry is a cue for human review. Detection unavailable may mean the phone cannot run video and analysis together. Test at a lower resolution. The local recorder can continue without online preview in this case.

Disconnect the router and charger, walk in, restore both, and check that the entry syncs and replays. Repeat with the screen locked. The phone must remain running for remote playback. A restart or force-stop requires opening Perch and restarting the camera. No automatic recovery from complete power loss is promised.

## Data and limits

In gate mode the phone rotates clips roughly every minute and prunes closed clips older than the selected window while recording. Storage pressure can shorten history. Stopped files persist until pruning resumes or app data is cleared. The phone keeps up to 500 entry timestamps. Offline events sync on reconnection within retention. Vercel and Upstash process timestamps, requested images and clips over TLS. They can see this data. Redis expires preview images after five seconds, uncollected clips after 45 seconds and the log snapshot after the configured window from the last sync. Provider backups may persist longer. This is a prototype with no production uptime guarantee.

## Source and tests

Use build-gate.sh with Android SDK 35, build tools 35.0.0, JDK 17+, zip, unzip, ANDROID_HOME and STOREPASS. Back up the generated signing key privately. LOCAL.md covers local operation only. TensorFlow Lite 2.14.0 AARs from Maven Central and the quantized COCO SSD MobileNet v1 model from https://storage.googleapis.com/download.tensorflow.org/models/tflite/coco_ssd_mobilenet_v1_1.0_quant_2018_06_29.zip are included. See TENSORFLOW-LICENSE.txt and FONT-LICENSE.txt.

The included GateTest runs with Java assertions enabled. CoreTest uses 1280×720 15 fps H.264 with access unit delimiters. Run test/website.py with a sample H.264 MP4, Chromium, Playwright, HTTPX and Node from the repository root. It uses a local mock Redis service. These tests do not establish real device performance or hosted connectivity.
