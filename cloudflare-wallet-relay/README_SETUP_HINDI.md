# Aura AI Wallet — Cloudflare Worker Free Tier + Dodo Payments Setup (हिंदी)

यह पूरा सर्वर कोड आपके **Cloudflare Workers Free Tier** पर चलता है (₹0 / \$0 मासिक) और दुनिया भर के **220+ देशों** (Cards + India UPI + Apple Pay / Google Pay / SEPA आदि) से पेमेंट लेकर **सिर्फ़ 1 डिवाइस के लिए** लाइसेंस GitHub के ज़रिए अपने-आप अनलॉक करता है।

---

## Step 1: Dodo Payments में 3 प्रोडक्ट बनाएँ (1 बार)
1. [Dodo Payments](https://dodopayments.com/) पर **Individual Account** खोलें (Oman या India बैंक के साथ KYC पूरा करें — कोई कंपनी रजिस्ट्रेशन ज़रूरी नहीं है, बैंक अकाउंट आपके KYC नाम से होना चाहिए)।
2. **Products → Create Product** में जाकर 3 **One-Time Payment** प्रोडक्ट बनाएँ:
   - **AURA Pro — 30 Days (1 Device):** `\$5.00 USD` → Product ID कॉपी करें (`pdt_...`)
   - **AURA Pro — 1 Year (1 Device):** *(जो USD कीमत आप तय करें)* → Product ID कॉपी करें (`pdt_...`)
   - **AURA Lifetime (1 Device):** `\$500.00 USD` → Product ID कॉपी करें (`pdt_...`)
3. **Developer → API Keys** से एक API Key बनाएँ (पहले Test Mode में टेस्ट करें, फिर Live Mode)।
4. तीनों `pdt_...` IDs को [wrangler.toml](wrangler.toml) में पेस्ट करें।

## Step 2: Cloudflare Worker Deploy करें (Free Tier)
1. इस फोल्डर (`cloudflare-wallet-relay/`) में रन करें:
   ```bash
   npx wrangler login
   npx wrangler kv namespace create AURA_SESSIONS
   ```
   मिले हुए KV `id` को `wrangler.toml` में uncomment करके डालें (इससे हर QR कोड सिर्फ़ **1 बार** ही चलेगा)।
2. अब चारों Secrets सुरक्षित रूप से Cloudflare में सेव करें (GitHub पर **कभी** push नहीं करना है):
   ```bash
   npx wrangler secret put DODO_API_KEY
   npx wrangler secret put DODO_WEBHOOK_SECRET
   npx wrangler secret put PAYMENT_ENC_PRIVATE_PKCS8_B64
   npx wrangler secret put GITHUB_PAT
   ```
   - `PAYMENT_ENC_PRIVATE_PKCS8_B64` बनाने के लिए अपने सुरक्षित ऑफ़लाइन key (`aura_payment_enc_private.pem`) पर चलाएँ:
     ```bash
     openssl pkcs8 -topk8 -nocrypt -in aura_payment_enc_private.pem -outform DER | base64 -w0
     ```
   - `GITHUB_PAT`: GitHub Fine-Grained Token (सिर्फ़ `Atul2041/VoiceAgentOS` के लिए **Actions: Read and write**)।
3. Deploy करें:
   ```bash
   npx wrangler deploy
   ```
   आपको लाइव URL मिलेगी, जैसे: `https://aura-wallet-relay.<your-subdomain>.workers.dev`

## Step 3: Dodo Webhook जोड़ें
- **Dodo Dashboard → Developer → Webhooks → Add Endpoint:**
  - URL: `https://aura-wallet-relay.<your-subdomain>.workers.dev/webhook/dodo`
  - Events: `payment.succeeded`, `refund.succeeded`, `dispute.opened`
- मिले हुए **`whsec_...`** secret को `npx wrangler secret put DODO_WEBHOOK_SECRET` से सेव करें।

## Step 4: Android APK से जोड़ें
- जैसे ही आपकी Worker URL मिल जाए, मुझे यहाँ भेज दीजिए — मैं `AuraLicenseManager.kt` में `PAYMENT_RELAY_URL = "https://.../pay"` सेट करके नया APK बिल्ड कर दूँगा।
- Live जाने से पहले `wrangler.toml` में `DODO_ENV = "live"` बदलकर फिर से `npx wrangler deploy` चलाएँ।
- ध्यान दें: GitHub repository `Atul2041/VoiceAgentOS` में `AURA_LICENSE_PRIVATE_KEY` secret भी एक बार जुड़ा होना ज़रूरी है।
