FROM node:20-slim
RUN apt-get update && apt-get install -y --no-install-recommends \
    openssh-client bsdutils curl git python3 nano ca-certificates \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY package.json .
RUN npm install --omit=dev
COPY server.js .
RUN mkdir -p /root/.ssh && printf 'Host *\n  StrictHostKeyChecking accept-new\n' > /root/.ssh/config
CMD ["sh","-c","[ -f /root/.ssh/id_ed25519 ] || ssh-keygen -q -t ed25519 -N '' -f /root/.ssh/id_ed25519; node server.js"]
