package br.edu.scanner.data.api;

import android.util.Log;

import androidx.annotation.NonNull;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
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
    private static final byte[] OFF_FALLBACK_IP = new byte[]{(byte) 213, (byte) 186, (byte) 33, (byte) 5};

    @NonNull
    @Override
    public List<InetAddress> lookup(@NonNull String hostname) throws UnknownHostException {
        try {
            // 1. Tenta a resolução padrão do sistema operacional
            List<InetAddress> systemAddresses = Dns.SYSTEM.lookup(hostname);
            if (!systemAddresses.isEmpty()) {
                return systemAddresses;
            }
        } catch (UnknownHostException e) {
            Log.w(TAG, "Falha no DNS do sistema para [" + hostname + "], acionando fallback: " + e.getMessage());
        }

        // 2. Fallback resiliente para domínios do Open Food Facts
        if (hostname.endsWith("openfoodfacts.org") || hostname.endsWith("openfoodfacts.net")) {
            List<InetAddress> fallbackAddresses = new ArrayList<>();
            try {
                fallbackAddresses.add(InetAddress.getByAddress(hostname, OFF_PRIMARY_IP));
                fallbackAddresses.add(InetAddress.getByAddress(hostname, OFF_FALLBACK_IP));
                Log.i(TAG, "Fallback DNS ativado com sucesso para " + hostname);
                return fallbackAddresses;
            } catch (UnknownHostException ex) {
                Log.e(TAG, "Erro ao criar endereço IP de fallback: " + ex.getMessage());
            }
        }

        throw new UnknownHostException("Não foi possível resolver o endereço [" + hostname + "] nem pelo sistema nem pelo fallback.");
    }
}
