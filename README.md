# Perch Gate

An Android camera with on-device person detection, a rolling local archive and a PIN-protected website for reviewing gate entries.

## Deploy from GitHub

Import this repository into Vercel and select **site** as the root directory. Choose **Other** as the framework preset and leave the build command empty. Create a dedicated Upstash Redis database. Add these production environment variables in Vercel before deploying.

| Name | Value |
| --- | --- |
| `VIEW_PIN` | Random 8–16 digit web PIN |
| `CAMERA_SECRET` | Random 48-character hexadecimal secret for pairing |
| `UPSTASH_REDIS_REST_URL` | HTTPS REST URL without a trailing slash |
| `UPSTASH_REDIS_REST_TOKEN` | Read/write REST token |

Keep these values out of Git. Enter the production URL and camera secret in the Android app under **Gate camera · Online settings**. Viewers use the web PIN.

Read the [setup guide](GATE.md) for costs, retention, gate calibration and testing. The web preview refreshes roughly once per second. Select a timestamp to request an MP4 from the phone. The Android app must be running for playback.

## Project files

- `site/` contains the viewer and Vercel API.
- `app/` contains the Android project and TensorFlow Lite assets.
- `build-gate.sh` builds the ARM Android app. Keep your signing key private.
- `test/` contains recorder, crossing and simulated browser tests.

See [local viewing](LOCAL.md) for the original Perch LAN features. Use the build instructions in [GATE.md](GATE.md) for this version.
