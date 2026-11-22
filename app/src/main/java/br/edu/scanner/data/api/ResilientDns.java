package br.edu.scanner.data.api;

import android.util.Log;

import androidx.annotation.NonNull;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Dns;

/**
 * Resolução de DNS com mecanismo de fallback resiliente.
 * Se o DNS padrão do sistema falhar (ex: DNS Privado instável, bloqueio de operadora ou roteador),
 * utiliza os IPs diretos dos servidores oficiais do Open Food Facts.
 */
public class ResilientDns implements Dns {

    private static final String TAG = "ResilientDns";

    // IPs oficiais dos servidores do Open Food Facts (OVH / Cloudflare Anycast)
    private static final byte[] OFF_PRIMARY_IP = new byte[]{(byte) 151, (byte) 115, (byte) 132, (byte) 10}; // 151.115.132.10
    private static final byte[] OFF_IMAGES_IP = new byte[]{(byte) 151, (byte) 115, (byte) 132, (byte) 13};  // 151.115.132.13 (images.openfoodfacts.org)
    private static final byte[] OFF_FALLBACK_IP = new byte[]{(byte) 213, (byte) 186, (byte) 33, (byte) 5};

    @NonNull
    @Override
    public List<InetAddress> lookup(@NonNull String hostname) throws UnknownHostException {
        List<InetAddress> combined = new ArrayList<>();
        try {
            // 1. Tenta a resolução padrão do sistema operacional primeiro
            List<InetAddress> systemAddresses = Dns.SYSTEM.lookup(hostname);
            if (!systemAddresses.isEmpty()) {
                combined.addAll(systemAddresses);
            }
        } catch (UnknownHostException e) {
            Log.w(TAG, "Falha no DNS do sistema para [" + hostname + "], acionando fallback: " + e.getMessage());
        }

        // 2. Fallback resiliente para domínios do Open Food Facts (como backup se o IP do sistema falhar na conexão)
        if (hostname.endsWith("openfoodfacts.org") || hostname.endsWith("openfoodfacts.net")) {
            addIfAbsent(combined, hostname.contains("images")
                    ? InetAddress.getByAddress(hostname, OFF_IMAGES_IP)
                    : InetAddress.getByAddress(hostname, OFF_PRIMARY_IP));
            addIfAbsent(combined, InetAddress.getByAddress(hostname, OFF_PRIMARY_IP));
            addIfAbsent(combined, InetAddress.getByAddress(hostname, OFF_FALLBACK_IP));
            if (!combined.isEmpty()) {
                return combined;
            }
        } else if (!combined.isEmpty()) {
            return combined;
        }

        throw new UnknownHostException("Não foi possível resolver o endereço [" + hostname + "] nem pelo sistema nem pelo fallback.");
    }

    private static void addIfAbsent(List<InetAddress> list, InetAddress address) {
        if (!list.contains(address)) {
            list.add(address);
        }
    }
}
