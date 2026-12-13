# Release decisions

Use mehransa96/GMTask for development. Leave the sibling checkout unchanged. Retain 1.12.1 until release gates pass. Keep guest builds independent of signing, Firebase and Google. Permit unsigned local release builds for shrinker checks, but disallow publication without an owner-supplied key. Keep non-Windows development compatibility for existing SecretStore tests. Never downgrade an encryption failure to unprotected storage.
