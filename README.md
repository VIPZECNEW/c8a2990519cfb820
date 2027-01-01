# IroGram

Recovered Android snapshot and incremental release patches, Cloudflare Worker, admin UI, database schema, protocol fixtures and tests. See README-13.6.0.md for build prerequisites and known limitations. Keep signing credentials outside this tree.

The working tree includes a post-13.6.0 server fix for Iranian phone normalization, duplicate imports and contact-only privacy. It does not change the published APK. Existing private conversations remain in dialogs. Only explicitly imported contacts populate the address book. Run locally with Node 24 and Python with httpx.

    cd native
    bash run10.sh test11.py
    node gift10.mjs
    node admin10.mjs
    node qa-more.mjs

If this checkout contains source.zip.part* files, first run these commands at the root.

    sha256sum -c SHA256SUMS
    cat source.zip.part* > source.zip
    unzip -n source.zip

The files in native and patch are the active server and client changes. Android contains the base snapshot. The signed base APK, external submodules, private config, Android SDK and signing key are separate.
