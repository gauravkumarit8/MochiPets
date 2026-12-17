# Play Console: Accessibility declaration for the status bar battery pet (full edition)

Use this only for the **full** edition. The **lite** edition has no Accessibility Service and needs none of this.
Google's rules change, so read each Play Console screen and Google's Accessibility API policy before you submit.

## Recommended order

1. Start the closed test with the **lite** edition (GitHub Actions, Release AAB, edition: lite).
2. While it runs, prepare this declaration, the demo video and the listing text.
3. When the closed test is done, or when you are ready, upload the **full** edition as a new release and submit the declaration.
4. If Google rejects the declaration, nothing is lost: keep shipping the lite edition.

## What Google asks for (summary of the policy)

- A prominent in-app disclosure and the user's consent before sending them to Accessibility settings. The service's own description cannot replace it. (The app does this in the Status bar battery pet screen.)
- A declaration in Play Console that explains why the app needs the API, with a short demo video.
- The use of the Accessibility API must be documented in the Play listing.
- The app must not set itself as an accessibility tool. Our service sets isAccessibilityTool to false.
- Apps should use narrower APIs when possible. For drawing above the status bar there is no narrower API: Android allows only an accessibility service to create a window there.

## Declaration answers (adapt to the exact questions shown)

**Is the app designed primarily to help people with disabilities (an accessibility tool)?**
No.

**What does the app use the Accessibility API for?**
To draw a small overlay (the pet face and battery percentage) on top of the system status bar, at the position of the battery indicator, using a window of type TYPE_ACCESSIBILITY_OVERLAY. Android allows only accessibility services to draw above the status bar.

**What user data does the service access, collect or share?**
None. The service declares no accessibility event types, sets canRetrieveWindowContent to false, never reads window content, never reads which app is open, and does not record or transmit anything. The only data it reads is the battery level, using Android's standard battery broadcast, and it stays on the device.

**Why can't a narrower API be used?**
Normal overlay windows (the Display over other apps permission) are drawn below the status bar. Only an accessibility overlay can be drawn above it, so there is no alternative for this feature.

**Is the feature optional and is consent obtained?**
Yes. The feature is optional and off until the user chooses it. The app shows an in-app disclosure explaining what the service does and does not do, and asks the user to agree before opening Android's Accessibility settings. The user can turn it off at any time.

## In-app disclosure text (already in the app)

Mochi Pets will use Android's Accessibility Service for one thing only: to draw your pet and battery level on top of the status bar. Android only lets accessibility services draw there.

What it does NOT do: it does not read your screen, other apps, messages, passwords or anything you type. It does not see which apps you open, and it does not collect, store or share any data.

You can turn it off at any time in Android Settings, Accessibility. The rest of Mochi Pets works without it.

## Demo video script (30 to 60 seconds, upload as an unlisted YouTube video)

1. Open Mochi Pets, tap Status bar battery pet.
2. Show the explanation text on the screen.
3. Tap Turn on. Show the disclosure dialog, then tap I agree.
4. Android Accessibility settings opens. Find Mochi Pets status bar and switch it on (accept Android's own confirmation).
5. Press Home. Show the badge on the status bar with the pet and battery percentage.
6. Open the settings again, change the style or position, and show the badge update.
7. Turn the service off in Accessibility settings and show that the badge disappears.

## Listing text to add (the policy requires documenting the use)

Add this to the full description of the full edition:

OPTIONAL STATUS BAR BATTERY PET
This optional feature shows your pet and battery percentage on top of the status bar. Android only allows an accessibility service to draw there, so Mochi Pets asks you to turn on its Accessibility Service. The service is used only for drawing this badge. It does not read your screen, other apps or anything you type, and it does not collect or share any data. You can turn it off at any time in Settings, Accessibility.

## Other things to update when shipping the full edition

- Privacy policy: already updated in docs/index.md (section: Status bar battery pet).
- Data safety form: no new data is collected by the service, so no new data type is declared. Re-check the form when you submit.
- Welcome and help text in the app already say the app never reads your screen. The status bar screen explains the Accessibility Service separately.

## Known limits of the feature

- The badge covers an area of the status bar. Phones place the battery icon differently, so the user may need to move and resize it with the sliders.
- The background is a solid color the user picks, so on apps with a different status bar color the badge may look like a box. Choose None to avoid covering the real icon.
- The hide in full-screen apps option is experimental and off by default.
- On Android 17 phones with Advanced Protection Mode, Android blocks accessibility services that are not accessibility tools, so the feature will not work there.
