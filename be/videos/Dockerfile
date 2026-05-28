FROM ubuntu:22.04

ENV DEBIAN_FRONTEND=noninteractive
ENV RTSP_SERVER=192.168.89.130
ENV RTSP_PORT=9554

RUN apt-get update && apt-get install -y \
    ffmpeg \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /videos

COPY sofa.mp4 /videos/
COPY kickboard.mp4 /videos/
COPY jump.mp4 /videos/
COPY garden2.mp4 /videos/
COPY garden.mp4 /videos/
COPY chair.mp4 /videos/

# Tạo entrypoint script để thay thế biến môi trường
RUN printf '#!/bin/bash\n' > /entrypoint.sh && \
    printf '\n' >> /entrypoint.sh && \
    printf 'RTSP_URL="rtsp://${RTSP_SERVER}:${RTSP_PORT}"\n' >> /entrypoint.sh && \
    printf 'echo "Pushing streams to: $RTSP_URL"\n' >> /entrypoint.sh && \
    printf '\n' >> /entrypoint.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i sofa.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp ${RTSP_URL}/cam01 &\n' >> /entrypoint.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i kickboard.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp ${RTSP_URL}/cam02 &\n' >> /entrypoint.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i jump.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp ${RTSP_URL}/cam03 &\n' >> /entrypoint.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i garden2.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp ${RTSP_URL}/cam04 &\n' >> /entrypoint.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i garden.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp ${RTSP_URL}/cam05 &\n' >> /entrypoint.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i chair.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp ${RTSP_URL}/cam06 &\n' >> /entrypoint.sh && \
    printf '\n' >> /entrypoint.sh && \
    printf 'wait\n' >> /entrypoint.sh

RUN chmod +x /entrypoint.sh

ENTRYPOINT ["/entrypoint.sh"]