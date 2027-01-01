package com.ridecomp.core.config

/** The project's own site, ridecomp.ai.id. */
public object SiteConfig {
    /**
     * Checks what scripts/sign-events.sh signs (D-400). Only the public half: the private one is outside the repo, in
     * ~/.ridecomp/ridecomp-site.pem. With another key here, older app versions no longer get new events.
     */
    public const val PUBLIC_KEY: String =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1SpSVtghA+UpLYdUdSEws+5Py7" +
            "TnXq7nOKym+aZRzyxKqrA0JS24MhBSwPBGKMsMmMpsBetrG0cEzRVG/vYT/w=="
}
