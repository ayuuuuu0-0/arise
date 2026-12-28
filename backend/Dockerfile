FROM node:22-alpine
WORKDIR /app
COPY package.json server.mjs ./
ENV PORT=8787
ENV TZ=Asia/Kolkata
EXPOSE 8787
CMD ["node", "server.mjs"]
