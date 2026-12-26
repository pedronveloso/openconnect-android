package net.openconnect_vpn.android.ui.about

/** A project whose work is in this app, and who holds its copyright. */
internal data class Credit(val name: String, val url: String, val notice: String)

internal val contributors = listOf(
    "Multi-protocol support, 2018-2019: Daniel Lenski <dlenski@gmail.com>",
    "Quick settings tile: Terry Yao",
    "Support for newer Android versions, 2024: Arthur K. <me@wzray.com>",
    "Copyright 2013-2014 Kevin Cernekee <cernekee@gmail.com>",
)

internal val libraries = listOf(
    Credit(
        "OpenVPN for Android",
        "https://github.com/schwabe/ics-openvpn",
        "Copyright 2012-2013 Arne Schwabe",
    ),
    Credit(
        "OpenConnect",
        "https://www.infradead.org/openconnect/",
        "Copyright 2008-2019 Intel Corporation. Author: David Woodhouse. LGPL 2.1",
    ),
    Credit(
        "GnuTLS",
        "https://www.gnutls.org/",
        "Copyright 2000-2019 Free Software Foundation, Inc. Author: Nikos Mavrogiannopoulos. LGPL 2.1+",
    ),
    Credit("GMP", "https://gmplib.org/", "Copyright Free Software Foundation, Inc. LGPL 3+ or GPL 2+"),
    Credit(
        "Nettle",
        "https://www.lysator.liu.se/~nisse/nettle/",
        "Copyright Niels Möller, Simon Josefsson and others. LGPL 3+ or GPL 2+",
    ),
    Credit(
        "Libtasn1",
        "https://www.gnu.org/software/libtasn1/",
        "Copyright Free Software Foundation, Inc. LGPL 2.1+",
    ),
    Credit(
        "Libxml2",
        "https://gitlab.gnome.org/GNOME/libxml2",
        "Copyright 1998-2003 Daniel Veillard. MIT",
    ),
    Credit("LZ4", "https://lz4.org/", "Copyright Yann Collet. BSD 2-Clause"),
    Credit("stoken", "https://github.com/stoken-dev/stoken", "Copyright 2012 Kevin Cernekee. LGPL 2.1+"),
    Credit(
        "curl",
        "https://curl.se/",
        "Copyright 1996-2023 Daniel Stenberg and contributors. curl license",
    ),
    Credit(
        "AndroidX and Jetpack Compose",
        "https://developer.android.com/jetpack",
        "Copyright The Android Open Source Project. Apache License 2.0",
    ),
    Credit(
        "Timber",
        "https://github.com/JakeWharton/timber",
        "Copyright 2013 Jake Wharton. Apache License 2.0",
    ),
    Credit(
        "In-app log viewer",
        "https://github.com/pedronveloso/Android-PNV-In-App-Logs-Viewer",
        "Copyright Pedro Veloso. Apache License 2.0",
    ),
    Credit(
        "DuckDuckGo Tracker Blocklists",
        "https://github.com/duckduckgo/tracker-blocklists",
        "Copyright Duck Duck Go, Inc. CC BY-NC-SA 4.0; app exception rules Apache License 2.0",
    ),
    Credit(
        "Material Symbols",
        "https://github.com/google/material-design-icons",
        "Copyright Google LLC. Apache License 2.0",
    ),
)
