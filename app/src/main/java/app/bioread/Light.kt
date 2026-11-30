package app.bioread

import android.os.IBinder
import android.os.Parcel

/**
 * Éclairage des liseuses Onyx (luminosité et température), par appel direct au service système
 * « onyx_device_service » (android.onyx.services.IOnyxDeviceService). Ses méthodes Java sont
 * bloquées aux applications, mais le service lui-même ne vérifie aucune permission : on lui
 * parle donc en binder brut, avec ses numéros de transaction (relevés dans le firmware du
 * Go 6 Gen II, Android 13). Types d'éclairage : 6 = température, 7 = luminosité, de 0 à 32.
 * Sur tout autre appareil, [available] est faux et rien n'est appelé.
 */
object Light {
    const val TEMPERATURE = 6
    const val BRIGHTNESS = 7

    private const val DESCRIPTOR = "android.onyx.services.IOnyxDeviceService"
    private const val SET = 17
    private const val GET = 18
    private const val MAX = 41

    private val binder: IBinder? by lazy {
        try {
            Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
                .invoke(null, "onyx_device_service") as? IBinder
        } catch (e: Throwable) {
            null
        }
    }

    private fun call(code: Int, vararg args: Int): Int? {
        val b = binder ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            for (a in args) data.writeInt(a)
            b.transact(code, data, reply, 0)
            reply.readException()
            if (code == SET) 0 else reply.readInt()
        } catch (e: Throwable) {
            null
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /** Vrai si l'appareil expose les deux réglages (luminosité et température). */
    val available: Boolean by lazy { Theme.eink && max(BRIGHTNESS) > 0 && max(TEMPERATURE) > 0 }

    fun max(type: Int) = call(MAX, type) ?: 0
    fun get(type: Int) = call(GET, type) ?: 0
    fun set(type: Int, value: Int) {
        call(SET, type, value, 0)
    }
}
