package com.hqzl.car

import okhttp3.CertificatePinner
import okhttp3.OkHttpClient

/**
 * TLS public-key pins. Only stable CA/root or intermediate SPKI hashes are pinned
 * (never short-lived leaf certificates), so normal certificate rotation keeps
 * working while user-installed CAs/proxies still cannot impersonate endpoints.
 */
internal object HqPinnedHttp {
    // Let's Encrypt YR2 intermediate + Root YR + ISRG Root X1.
    private val MOIBOX_PINS = arrayOf(
        "sha256/nWN7PSep5XDQdge5zK24CnCRXHr3KvzhKEGxsdqCX9E=",
        "sha256/fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=",
        "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=",
    )
    // Stable roots only for legacy surge endpoint.
    private val SURGE_PINS = arrayOf(
        "sha256/fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=",
        "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=",
    )
    // GeoTrust TLS RSA CA G1 + DigiCert Global Root G2 (CDN chain).
    private val CDN_PINS = arrayOf(
        "sha256/SDG5orEv8iX6MNenIAxa8nQFNpROB/6+llsZdXHZNqs=",
        "sha256/i7WTqTvh0OioIruIfFR4kMPnBqrS2rdiVPl/s2uC/CY=",
    )

    fun pinMoibox(builder: OkHttpClient.Builder): OkHttpClient.Builder =
        builder.certificatePinner(
            CertificatePinner.Builder()
                .add("moibox.fnos.net", *MOIBOX_PINS)
                .build()
        )

    fun pinSurge(builder: OkHttpClient.Builder): OkHttpClient.Builder =
        builder.certificatePinner(
            CertificatePinner.Builder()
                .add("hqlink-upd.surge.sh", *SURGE_PINS)
                .build()
        )

    fun pinUpdate(builder: OkHttpClient.Builder): OkHttpClient.Builder =
        builder.certificatePinner(
            CertificatePinner.Builder()
                .add("moibox.fnos.net", *MOIBOX_PINS)
                .add("aka.doubaocdn.com", *CDN_PINS)
                .build()
        )
}