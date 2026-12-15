-- Lát cắt 0: Khởi tạo extension bắt buộc cho tìm kiếm trigram và ràng buộc không chồng khoảng thời gian
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS btree_gist;
