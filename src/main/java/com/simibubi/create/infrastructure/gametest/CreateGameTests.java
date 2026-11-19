package com.simibubi.create.infrastructure.gametest;

import java.util.Collection;

import com.simibubi.create.infrastructure.gametest.tests.TestContraptions;
import com.simibubi.create.infrastructure.gametest.tests.TestFluids;
import com.simibubi.create.infrastructure.gametest.tests.TestItems;
import com.simibubi.create.infrastructure.gametest.tests.TestMisc;
import com.simibubi.create.infrastructure.gametest.tests.TestProcessing;
import com.simibubi.create.infrastructure.gametest.tests.TestRegressions;
import com.simibubi.create.infrastructure.gametest.tests.TestFabricBridge;
import com.simibubi.create.infrastructure.gametest.tests.TestFabricPortFixes;
import com.simibubi.create.infrastructure.gametest.tests.TestExtendedDrawers;
import com.simibubi.create.infrastructure.gametest.tests.TestExtendedDrawersContraption;

import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

import com.simibubi.create.foundation.event.bus.SubscribeEvent;
import com.simibubi.create.foundation.event.bus.EventBusSubscriber;
import com.simibubi.create.foundation.event.RegisterGameTestsEvent;

@EventBusSubscriber
public class CreateGameTests {
	private static final Class<?>[] testHolders = {
			TestContraptions.class,
			TestFluids.class,
			TestItems.class,
			TestMisc.class,
			TestProcessing.class,
			TestRegressions.class,
			TestFabricBridge.class,
			TestFabricPortFixes.class,
			TestExtendedDrawers.class,
			TestExtendedDrawersContraption.class
	};

	@SubscribeEvent
	public static void registerTests(RegisterGameTestsEvent event) {
	    event.register(CreateGameTests.class);
	}

	@GameTestGenerator
	public static Collection<TestFunction> generateTests() {
		return CreateTestFunction.getTestsFrom(testHolders);
	}
}
