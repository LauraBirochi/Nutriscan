package br.edu.scanner.presentation.viewmodel;

import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;

/**
 * {@link MutableLiveData} seguro para atualização tanto em threads de background
 * quanto em testes unitários JVM sem depender do {@link Looper} principal do Android.
 */
public class SafeMutableLiveData<T> extends MutableLiveData<T> {

    private volatile T latestValue;

    public SafeMutableLiveData() {
        super();
    }

    public SafeMutableLiveData(T initialValue) {
        super();
        this.latestValue = initialValue;
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper != null) {
            if (mainLooper.getThread() == Thread.currentThread()) {
                super.setValue(initialValue);
            } else {
                super.postValue(initialValue);
            }
        }
    }

    @Override
    public void setValue(T value) {
        this.latestValue = value;
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper != null) {
            if (mainLooper.getThread() == Thread.currentThread()) {
                super.setValue(value);
            } else {
                super.postValue(value);
            }
        }
    }

    @Override
    public void postValue(T value) {
        this.latestValue = value;
        if (Looper.getMainLooper() != null) {
            super.postValue(value);
        }
    }

    @Nullable
    @Override
    public T getValue() {
        return latestValue;
    }
}
