# TA'LIM NAZORATI (Android)

O‘quv markazlari va repetitorlar uchun test (onlayn + OMR skaner), Rasch tahlili, davomat, uy vazifalari, oylik to‘lovlar, Admin / O‘qituvchi / Ota-ona kabinetlari, **Neon PostgreSQL** bulut bazasi va avto-yangilanish tizimiga ega Android ilovasi.

## 1. Neon PostgreSQL bazasini ulash (Bir martalik sozlash)

Ilova Google/Firebase hisobisiz, **faqat kod va login** orqali ishlaydi va barcha ma’lumotlarni Neon PostgreSQL bazasida saqlaydi (jadvallar birinchi kirishda avtomatik yaratiladi).

1. [neon.tech](https://neon.tech) saytida bepul loyiha yarating va **Connection string** manzilini nusxalang (`postgresql://user:password@ep-....neon.tech/neondb?sslmode=require`).
2. **AI Studio**da: **Secrets** paneliga `NEON_DATABASE_URL` nomi bilan shu manzilni kiriting.
3. **GitHub**da APK yig‘ish uchun: GitHub omboringizda **Settings -> Secrets and variables -> Actions -> New repository secret** bo‘limiga kiring, nomini `NEON_DATABASE_URL` deb yozing va qiymatiga Neon manzilini saqlang.

## 2. GitHub orqali tayyor APK yig‘ish

1. Loyihani GitHub omboriga yuklang (**Push to GitHub**).
2. GitHub’dagi **Actions -> Build Android APK** bo‘limida jarayon avtomatik boshlanadi.
3. Jarayon tugagach (`talim-nazorati-apk` artifact), tayyor APK faylini yuklab olib telefoningizga o‘rnating.

## 3. Avto-yangilanish (Auto-Update) tizimini ishlatish

1. Ilova ichidagi **Sozlamalar -> Ilova yangilanishi (Avto-yangilanish)** bo‘limida GitHub omboringiz nomini (masalan: `username/talim-nazorati`) kiriting va saqlang.
2. Keyingi yangilanish chiqarmoqchi bo‘lganingizda GitHub **Actions -> Build Android APK -> Run workflow** tugmasini bosib, masalan `v1.1` deb teg kiriting (yoki git teg `v1.1` push qiling).
3. GitHub avtomatik yangi APK’ni **Releases** bo‘limiga chiqaradi — ilovaga kirgan barcha foydalanuvchilarga yangi versiya haqida xabar oynasi avtomatik chiqadi.
