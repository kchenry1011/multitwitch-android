# MultiTwitch Chromecast Web Receiver

Host `receiver.html` on any free HTTPS static host (GitHub Pages, Cloudflare Pages, or Render Static Site).

## Quick Setup (5 minutes)

1. **Host `receiver.html` over HTTPS**
   - Example (GitHub Pages): push `receiver.html` to a repo and enable Pages → URL looks like `https://<username>.github.io/<repo>/receiver.html`.
   - Test it in a desktop browser first by visiting:
     `https://<your-host>/receiver.html?demo=saltydolphin,ironboffin`

2. **Register a Custom Receiver in Google Cast Console**
   - Sign up / sign in at **https://cast.google.com/publish/** (one-time $5 Google Cast Developer fee).
   - Click **Add New Application** → choose **Custom Receiver**.
   - Give it a name (e.g., `MultiTwitch`) and paste your HTTPS `receiver.html` URL.
   - Save — Google will give you an 8-character **Application ID** (e.g., `A1B2C3D4`).

3. **Register your Chromecast device for private testing** (no public publishing needed)
   - In the Cast Console under **Cast Receiver Devices**, click **Add New Device** and enter your Chromecast / Google TV serial number (found in Google Home app → Device Settings → Device Information).
   - Reboot your Chromecast once (takes ~15 minutes for Google to sync the device whitelist the first time).

4. **Enter your Cast App ID in the MultiTwitch Android app**
   - Either paste your 8-character App ID in the app's **Cast** dialog (saved locally; restart app once), **or** set `CAST_APP_ID` in `app/build.gradle.kts` and rebuild.
