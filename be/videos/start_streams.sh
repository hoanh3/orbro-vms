FROM ubuntu:22.04

# Tránh interactive prompts khi cài đặt
ENV DEBIAN_FRONTEND=noninteractive

# Cài đặt ffmpeg
RUN apt-get update && apt-get install -y \
    ffmpeg \
    && rm -rf /var/lib/apt/lists/*

# Tạo thư mục để chứa video
WORKDIR /videos

# Copy 6 file mp4 vào container
COPY sofa.mp4 /videos/
COPY kickboard.mp4 /videos/
COPY jump.mp4 /videos/
COPY garden2.mp4 /videos/
COPY garden.mp4 /videos/
COPY chair.mp4 /videos/

# Tạo script start_streams.sh với đúng format
RUN printf '#!/bin/bash\n' > /start_streams.sh && \
    printf '\n' >> /start_streams.sh && \
    printf 'echo "Starting RTSP streams..."\n' >> /start_streams.sh && \
    printf '\n' >> /start_streams.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i sofa.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp rtsp://192.168.89.130:9554/cam01 &\n' >> /start_streams.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i kickboard.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp rtsp://192.168.89.130:9554/cam02 &\n' >> /start_streams.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i jump.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp rtsp://192.168.89.130:9554/cam03 &\n' >> /start_streams.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i garden2.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp rtsp://192.168.89.130:9554/cam04 &\n' >> /start_streams.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i garden.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp rtsp://192.168.89.130:9554/cam05 &\n' >> /start_streams.sh && \
    printf 'ffmpeg -re -stream_loop -1 -i chair.mp4 -an -c:v libx264 -preset veryfast -tune zerolatency -pix_fmt yuv420p -g 30 -b:v 2M -maxrate 2M -bufsize 4M -rtsp_transport tcp -f rtsp rtsp://192.168.89.130:9554/cam06 &\n' >> /start_streams.sh && \
    printf '\n' >> /start_streams.sh && \
    printf 'wait\n' >> /start_streams.sh

RUN chmod +x /start_streams.sh

# Kiểm tra script (debug)
RUN cat /start_streams.sh && file /start_streams.sh

# Chạy script khi container start
CMD ["/bin/bash", "/start_streams.sh"]