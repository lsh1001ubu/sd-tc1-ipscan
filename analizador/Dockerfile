FROM python:3.10-alpine

# Install system command tools: whois, ping (iputils version allows timeouts), and traceroute
RUN apk update && \
    apk add --no-cache whois iputils traceroute nmap nmap-scripts

# Set working directory
WORKDIR /app

# Install flask
RUN pip install --no-cache-dir flask

# Copy source code
COPY app.py /app/app.py

# Expose port
EXPOSE 5000

# Run flask app
CMD ["python", "app.py"]
