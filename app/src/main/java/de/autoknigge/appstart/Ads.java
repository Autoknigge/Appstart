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
}
