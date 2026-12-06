package com.zcshow.gogogo.license;

import android.util.Base64;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;

public final class LicenseCrypto {
    private LicenseCrypto() {}
    private static byte[] b64d(String s) { return Base64.decode(s, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING); }
    public static JSONObject verify(String token) throws Exception {
        String[] parts = token.split("\\.");
        if (parts.length != 2) throw new IllegalArgumentException("令牌格式错误");
        byte[] data = b64d(parts[0]);
        byte[] sig = b64d(parts[1]);
        byte[] pubBytes = b64d(LicenseConfig.PUBLIC_KEY_B64);
        Ed25519PublicKeyParameters pub = new Ed25519PublicKeyParameters(pubBytes, 0);
        Ed25519Signer signer = new Ed25519Signer();
        signer.init(false, pub);
        signer.update(data, 0, data.length);
        if (!signer.verifySignature(sig)) throw new SecurityException("签名无效");
        return new JSONObject(new String(data, StandardCharsets.UTF_8));
    }
}