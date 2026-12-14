# Release decisions

Use mehransa96/GMTask for development. Leave the sibling checkout unchanged. Keep Windows 1.13.0 as the stable release while validating 2.0.0 on a separate branch. Keep guest builds independent of signing, Firebase and Google. Permit unsigned local release builds for shrinker checks, but disallow publication without an owner-supplied key. Keep non-Windows development compatibility for existing SecretStore tests. Never downgrade an encryption failure to unprotected storage.
