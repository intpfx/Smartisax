package com.smartisax.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import kotlin.Metadata;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowApplication;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class PortalBootReceiverCompatibilityTest {
    private Application application;
    private ShadowApplication shadowApplication;
    private PortalBootReceiver receiver;

    @Before
    public void setUp() {
        application = ApplicationProvider.getApplicationContext();
        shadowApplication = Shadows.shadowOf(application);
        receiver = new PortalBootReceiver();
        DevicePortalService.setAutoStartEnabled(application, false);
        drainStartedServices();
    }

    @Test
    public void outerJavaAbiStaysExact() throws Exception {
        Class<?> owner = PortalBootReceiver.class;
        assertTrue(Modifier.isPublic(owner.getModifiers()));
        assertTrue(Modifier.isFinal(owner.getModifiers()));
        assertEquals(BroadcastReceiver.class, owner.getSuperclass());
        Constructor<?> constructor = owner.getConstructor();
        assertTrue(Modifier.isPublic(constructor.getModifiers()));
        assertEquals(
                Arrays.asList("onReceive(android.content.Context,android.content.Intent)"),
                Arrays.stream(owner.getDeclaredMethods())
                        .filter(method -> Modifier.isPublic(method.getModifiers()))
                        .map(PortalBootReceiverCompatibilityTest::methodSignature)
                        .sorted()
                        .collect(Collectors.toList()));
    }

    @Test
    public void kotlinOwnerAddsMetadataWithoutCompanionOrInstance() {
        Class<?> owner = PortalBootReceiver.class;
        assertTrue(owner.isAnnotationPresent(Metadata.class));
        assertFalse(Arrays.stream(owner.getDeclaredFields())
                .anyMatch(field -> field.getName().equals("Companion")
                        || field.getName().equals("INSTANCE")));
        assertFalse(Arrays.stream(owner.getDeclaredMethods())
                .anyMatch(method -> method.getName().startsWith("access$")));
    }

    @Test
    public void nullContextOrIntentIsIgnored() {
        receiver.onReceive(null, new Intent(Intent.ACTION_BOOT_COMPLETED));
        receiver.onReceive(application, null);
        assertNull(shadowApplication.peekNextStartedService());
    }

    @Test
    public void nullOrUnknownActionIsIgnoredWhenEnabled() {
        DevicePortalService.setAutoStartEnabled(application, true);
        receiver.onReceive(application, new Intent());
        receiver.onReceive(application, new Intent("com.smartisax.browser.UNRELATED"));
        assertNull(shadowApplication.peekNextStartedService());
    }

    @Test
    public void acceptedActionsAreIgnoredWhenAutoStartIsDisabled() {
        receiver.onReceive(application, new Intent(Intent.ACTION_BOOT_COMPLETED));
        receiver.onReceive(application, new Intent(Intent.ACTION_MY_PACKAGE_REPLACED));
        assertNull(shadowApplication.peekNextStartedService());
    }

    @Test
    public void bootCompletedStartsPortalWithExactReason() {
        assertStartFor(Intent.ACTION_BOOT_COMPLETED);
    }

    @Test
    public void packageReplacedStartsPortalWithExactReason() {
        assertStartFor(Intent.ACTION_MY_PACKAGE_REPLACED);
    }

    @Test
    public void runtimeFailureFromStartIsSwallowed() {
        DevicePortalService.setAutoStartEnabled(application, true);
        Context throwing = new ContextWrapper(application) {
            @Override
            public Context getApplicationContext() {
                return this;
            }

            @Override
            public ComponentName startService(Intent service) {
                throw new IllegalStateException("expected");
            }
        };
        receiver.onReceive(throwing, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertNull(shadowApplication.peekNextStartedService());
    }

    @Test
    public void receiverUsesApplicationContextForPortalStart() {
        DevicePortalService.setAutoStartEnabled(application, true);
        AtomicBoolean originalStartCalled = new AtomicBoolean();
        AtomicBoolean applicationStartCalled = new AtomicBoolean();
        Context distinctApplicationContext = new ContextWrapper(application) {
            @Override
            public ComponentName startService(Intent service) {
                applicationStartCalled.set(true);
                return application.startService(service);
            }
        };
        Context wrapped = new ContextWrapper(application) {
            @Override
            public Context getApplicationContext() {
                return distinctApplicationContext;
            }

            @Override
            public ComponentName startService(Intent service) {
                originalStartCalled.set(true);
                throw new AssertionError("receiver passed original Context");
            }
        };
        receiver.onReceive(wrapped, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertFalse(originalStartCalled.get());
        assertTrue(applicationStartCalled.get());
        Intent started = shadowApplication.getNextStartedService();
        assertEquals(application.getPackageName(), started.getComponent().getPackageName());
        assertEquals(DevicePortalService.class.getName(), started.getComponent().getClassName());
    }

    private void assertStartFor(String action) {
        DevicePortalService.setAutoStartEnabled(application, true);
        receiver.onReceive(application, new Intent(action));
        Intent started = shadowApplication.getNextStartedService();
        assertEquals(new ComponentName(application, DevicePortalService.class), started.getComponent());
        assertEquals(DevicePortalService.ACTION_START, started.getAction());
        assertEquals(action, started.getStringExtra(DevicePortalService.EXTRA_START_REASON));
        assertNull(shadowApplication.peekNextStartedService());
    }

    private void drainStartedServices() {
        while (shadowApplication.getNextStartedService() != null) {
            // Drain cross-test Robolectric state.
        }
    }

    private static String methodSignature(Method method) {
        return method.getName() + "("
                + Arrays.stream(method.getParameterTypes())
                        .map(Class::getName)
                        .collect(Collectors.joining(","))
                + ")";
    }
}
