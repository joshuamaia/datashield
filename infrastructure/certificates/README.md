# Extra certificate authority

Some antivirus products and corporate proxies inspect TLS and re-sign it with their own authority. The host trusts that
authority, the build containers do not, and `npm ci` or Maven fail with *unable to verify the first certificate*.

Export the public certificate of that authority (PEM) to `local-ca.crt` in this folder and add this line to `.env`:

```
EXTRA_CA_FILE=./infrastructure/certificates/local-ca.crt
```

It is mounted as a build secret: it is used while dependencies are downloaded and is not stored in any image. Verification
stays enabled. `local-ca.crt` is ignored by Git. `none.crt` is an empty placeholder for everybody else.
