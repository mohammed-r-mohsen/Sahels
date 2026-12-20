# سَهلْس الصحية (Sahels) — نظام إدارة وحجز العيادات المصغّر

نظام إدارة مواعيد عيادات متعدد المستأجرين (Multi-Tenant SaaS) مبني بـ **Spring Boot 3.5.6 / Java 21** ومضبوط للعمل عبر Docker ضمن استهلاك ذاكرة **≤ 1 GB RAM**.

## المعمارية والخدمات (Microservices)
1. **config-server (`8888`)**: خادم الإعدادات المركزي للخدمات.
2. **discovery-server (`8761`)**: سجل الخدمات (Netflix Eureka).
3. **clinic-service (`8081`)**: إدارة العيادات والأطباء (`Doctor` مع حقل `consultationFee`) وحسابات الدخول (`ClinicUser` بتشفير `PBKDF2WithHmacSHA256` بـ **600,000** دورة). يتصل بقاعدة `clinicdb` عبر مستخدم غير مشرف (`sahels_clinic`).
4. **appointment-service (`8082`)**: إدارة المواعيد (`POST`، `GET`، `DELETE /api/appointments/{id}`) ومنع تضارب المواعيد (`409 Conflict`) مع عزل صفوف قاعدة البيانات `appointmentdb` عبر **PostgreSQL FORCE ROW LEVEL SECURITY (`clinic_isolation_policy`)** ومستخدم `sahels_app` (`NOSUPERUSER NOBYPASSRLS`).
5. **api-gateway (`8080`)**: التحقق من توكين `JWT` الموقّع (`HMAC-SHA256` عبر متغير البيئة `JWT_SECRET`)، فرض العزل الصارم ومنع الوصول العابر للعيادات (`403`)، تحديد الضغط (`RATE_LIMIT_PER_MIN` افتراضياً 30 طلب/دقيقة)، توجيه الطلبات داخلياً عبر Eureka، ومساعد حجز ذكي محلي.

## تنويهات الأمان والنزاهة البحثية
- **المتغيرات البيئية**: انسخ `.env.example` إلى `.env` وغيّر `JWT_SECRET` قبل النشر في أي بيئة مشتركة.
- **المساعد الذكي ومنقّح PII**: مبنيان بمحرك قواعد حتمي وتعبيرات قياسية (Regex) عربية/إنجليزية للعمل محلياً بدون نموذج LLM خارجي أو خادم Presidio.
- **مؤشرات `/api/research/benchmark`**: تحمل علامة `simulated: true` وتُعرض كمحاكاة تعليمية توضيحية فقط.

## التشغيل عبر Docker Compose
```bash
cp .env.example .env
docker compose down -v
docker compose build
docker compose up -d
```
- الواجهة وبوابة API: `http://localhost:8080`
- لوحة Eureka: `http://localhost:8761`
- بيانات الدخول التجريبية (للتجربة المحلية فقط): `clinic1` أو `clinic2` بكلمة المرور `1234`.
