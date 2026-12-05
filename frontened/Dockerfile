# Build stage
FROM node:20-alpine AS build

# Set working directory
WORKDIR /app

# Copy package files
COPY package*.json ./

# Install dependencies
RUN npm ci

# Copy source code
COPY . .

# Build args for React env vars
ARG REACT_APP_API_URL=http://localhost:8080/api
ARG REACT_APP_SUPPORT_EMAIL=
ARG REACT_APP_SUPPORT_PHONE=
ENV REACT_APP_API_URL=$REACT_APP_API_URL
ENV REACT_APP_SUPPORT_EMAIL=$REACT_APP_SUPPORT_EMAIL
ENV REACT_APP_SUPPORT_PHONE=$REACT_APP_SUPPORT_PHONE

# Build the application
RUN npm run build

# Production stage
FROM nginx:alpine

# Copy built files to nginx
COPY --from=build /app/build /usr/share/nginx/html

# Copy nginx configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Expose port
EXPOSE 80

# Start nginx
CMD ["nginx", "-g", "daemon off;"]
