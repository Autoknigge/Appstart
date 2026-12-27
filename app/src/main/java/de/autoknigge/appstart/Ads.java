package de.autoknigge.appstart;

import android.app.Activity;
import android.util.DisplayMetrics;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.MobileAds;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/** Banner am Fuß der App mit Einwilligungsabfrage (UMP). Nur die App selbst zeigt Werbung, nie die Hintergrundstarts. */
final class Ads {
    private static boolean started;
    private static boolean openAdTried;

    static AdView attach(Activity a, LinearLayout container) {
        AdView ad = new AdView(a);
        ad.setAdUnitId(a.getString(R.string.ad_banner_id));
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        ad.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a, (int) (dm.widthPixels / dm.density)));
        container.addView(ad, new LinearLayout.LayoutParams(-1, -2));
        ConsentInformation info = UserMessagingPlatform.getConsentInformation(a);
        info.requestConsentInfoUpdate(a, new ConsentRequestParameters.Builder().build(),
                () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(a, error -> start(info, ad)),
                error -> start(info, ad));
        start(info, ad); // gespeicherte Einwilligung aus früheren Starts
        return ad;
    }

    private static void start(ConsentInformation info, AdView ad) {
        if (!info.canRequestAds()) return;
        if (!started) {
            started = true;
            MobileAds.initialize(ad.getContext());
        }
        if (!ad.isLoading()) ad.loadAd(new AdRequest.Builder().build());
        if (ad.getContext() instanceof Activity) preloadInter((Activity) ad.getContext());
        if (!openAdTried && ad.getContext() instanceof Activity) { // Start-Anzeige nur einmal je App-Start
            openAdTried = true;
            Activity a = (Activity) ad.getContext();
            AppOpenAd.load(a, a.getString(R.string.ad_start_id), new AdRequest.Builder().build(),
                    new AppOpenAd.AppOpenAdLoadCallback() {
                        @Override
                        public void onAdLoaded(AppOpenAd open) {
                            if (!a.isFinishing() && !a.isDestroyed()) open.show(a);
                        }

                        @Override
                        public void onAdFailedToLoad(LoadAdError error) { }
                    });
        }
    }

    private static com.google.android.gms.ads.interstitial.InterstitialAd inter;
    private static boolean interLoading;
    private static long lastInter;

    /** Lädt die Zwischenanzeige im Voraus (nur wenn Werbung erlaubt ist). */
    static void preloadInter(Activity a) {
        if (inter != null || interLoading) return;
        if (!UserMessagingPlatform.getConsentInformation(a).canRequestAds()) return;
        interLoading = true;
        com.google.android.gms.ads.interstitial.InterstitialAd.load(a.getApplicationContext(), a.getString(R.string.ad_inter_id),
                new AdRequest.Builder().build(),
                new com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(com.google.android.gms.ads.interstitial.InterstitialAd ad) {
                        inter = ad;
                        interLoading = false;
                    }

                    @Override
                    public void onAdFailedToLoad(LoadAdError error) {
                        interLoading = false;
                    }
                });
    }

    /** Nach einer von Hand ausgelösten Aktion (Speichern, Export, Import): höchstens alle 5 Minuten, nie im Hintergrund. */
    static void showInter(Activity a) {
        long now = android.os.SystemClock.elapsedRealtime();
        com.google.android.gms.ads.interstitial.InterstitialAd ad = inter;
        if (ad == null || a.isFinishing() || a.isDestroyed() || now - lastInter < 300_000L) {
            preloadInter(a);
            return;
        }
        ad.setFullScreenContentCallback(new com.google.android.gms.ads.FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                inter = null;
                preloadInter(a);
            }

            @Override
            public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError e) {
                inter = null;
                preloadInter(a);
            }
        });
        lastInter = now;
        inter = null;
        ad.show(a);
    }

    /** Werbe-Einstellungen erneut öffnen (Pflicht in der EU). */
    static void privacyOptions(Activity a) {
        ConsentInformation info = UserMessagingPlatform.getConsentInformation(a);
        if (info.getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            UserMessagingPlatform.showPrivacyOptionsForm(a, error -> { });
        } else {
            Toast.makeText(a, "Keine Werbe-Einstellungen nötig", Toast.LENGTH_SHORT).show();
        }
    }

    private static com.google.android.gms.ads.nativead.NativeAd nativeAd;

    /** Native Anzeige im Verlauf. Bleibt unsichtbar, wenn Werbung nicht erlaubt oder nicht verfügbar ist. */
    static void loadNative(Activity a, LinearLayout container) {
        container.setVisibility(android.view.View.GONE);
        if (!UserMessagingPlatform.getConsentInformation(a).canRequestAds()) return;
        new com.google.android.gms.ads.AdLoader.Builder(a, a.getString(R.string.ad_native_id))
                .forNativeAd(ad -> {
                    if (a.isDestroyed() || a.isFinishing()) { ad.destroy(); return; }
                    if (nativeAd != null) nativeAd.destroy();
                    nativeAd = ad;
                    container.removeAllViews();
                    container.addView(buildNative(a, ad), new LinearLayout.LayoutParams(-1, -2));
                    container.setVisibility(android.view.View.VISIBLE);
                })
                .withAdListener(new com.google.android.gms.ads.AdListener() {
                    @Override
                    public void onAdFailedToLoad(LoadAdError error) { container.setVisibility(android.view.View.GONE); }
                })
                .build().loadAd(new AdRequest.Builder().build());
    }

    static void releaseNative() {
        if (nativeAd != null) { nativeAd.destroy(); nativeAd = null; }
    }

    private static android.view.View buildNative(Activity a, com.google.android.gms.ads.nativead.NativeAd ad) {
        float d = a.getResources().getDisplayMetrics().density;
        com.google.android.gms.ads.nativead.NativeAdView view = new com.google.android.gms.ads.nativead.NativeAdView(a);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        android.widget.TextView badge = new android.widget.TextView(a);
        badge.setText("Anzeige");
        badge.setTextSize(11);
        badge.setTextColor(0xFF1A1200);
        badge.setBackgroundColor(0xFFE3B341);
        badge.setPadding((int) (6 * d), (int) (1 * d), (int) (6 * d), (int) (1 * d));
        col.addView(badge, new LinearLayout.LayoutParams(-2, -2));
        android.widget.TextView head = new android.widget.TextView(a);
        head.setText(ad.getHeadline());
        head.setTextSize(16);
        head.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lh = new LinearLayout.LayoutParams(-1, -2);
        lh.topMargin = (int) (6 * d);
        col.addView(head, lh);
        view.setHeadlineView(head);
        com.google.android.gms.ads.nativead.MediaView media = new com.google.android.gms.ads.nativead.MediaView(a);
        LinearLayout.LayoutParams lm = new LinearLayout.LayoutParams(-1, (int) (150 * d));
        lm.topMargin = (int) (6 * d);
        col.addView(media, lm);
        view.setMediaView(media);
        if (ad.getBody() != null) {
            android.widget.TextView body = new android.widget.TextView(a);
            body.setText(ad.getBody());
            body.setTextSize(13);
            LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, -2);
            lb.topMargin = (int) (6 * d);
            col.addView(body, lb);
            view.setBodyView(body);
        }
        if (ad.getCallToAction() != null) {
            android.widget.Button cta = new android.widget.Button(a);
            cta.setText(ad.getCallToAction());
            cta.setAllCaps(false);
            cta.setClickable(false); // Klicks verarbeitet das Werbe-SDK
            LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(-1, -2);
            lc.topMargin = (int) (8 * d);
            col.addView(cta, lc);
            view.setCallToActionView(cta);
        }
        view.addView(col);
        view.setNativeAd(ad);
        return view;
    }
}
