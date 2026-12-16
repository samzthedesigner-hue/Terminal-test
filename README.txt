GAPTERM

1) GitHub: make a PRIVATE repo, push this folder.
   Repo > Settings > Secrets and variables > Actions > New secret:
   Name: TOKEN   Value: your long random string.
2) Render: New > Web Service > pick the repo > Runtime: Docker >
   Root Directory: server > Environment: TOKEN = the same string > Deploy.
3) Push again (or Actions > Run workflow). Download GapTerm.apk from Releases.
4) App: Vault > paste Render link > Save > Connect.
