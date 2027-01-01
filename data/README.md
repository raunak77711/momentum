# data/

Momentum stores its local data here when it is started from the project folder
(`ant run`). The contents are private: `users.csv` holds account salts and
password hashes, `users/<username>/` holds each person's records, and
`audit-log.csv` lists what an administrator changed. Zip files in `backups/`
contain all of this, so keep them just as safe.

Everything in this folder except this README is ignored by git.
To use another folder, start the app with `-Dmomentum.data.dir=<path>`.
