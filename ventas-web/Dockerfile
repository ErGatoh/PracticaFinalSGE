FROM nginx:1.27-alpine
COPY ventas-web/*.html /usr/share/nginx/html/
COPY ventas-web/css/ /usr/share/nginx/html/css/
COPY ventas-web/js/ /usr/share/nginx/html/js/
COPY ventas-web/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
