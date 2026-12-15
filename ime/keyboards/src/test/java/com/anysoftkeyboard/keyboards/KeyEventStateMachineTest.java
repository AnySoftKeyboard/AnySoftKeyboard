package com.anysoftkeyboard.keyboards;

import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.keyboards.KeyEventStateMachine.State;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class KeyEventStateMachineTest {

  @Test
  public void testSingleAndMultiKeySequence() {
    KeyEventStateMachine machine = new KeyEventStateMachine();
    machine.addSequence(new int[] {'a', 'b'}, 'X');

    Assert.assertEquals(State.NO_MATCH, machine.addKeyCode('a'));
    Assert.assertEquals(0, machine.getCharacter());

    Assert.assertEquals(State.FULL_MATCH, machine.addKeyCode('b'));
    Assert.assertEquals('X', machine.getCharacter());
    Assert.assertEquals(2, machine.getSequenceLength());
  }

  @Test
  public void testMultiTapRewindToFirstChar() {
    KeyEventStateMachine machine = new KeyEventStateMachine();
    machine.addSequence(new int[] {'k'}, '1');
    machine.addSequence(new int[] {'k', 'k'}, '2');
    machine.addSequence(new int[] {'k', 'k', 'k'}, KeyEventStateMachine.KEYCODE_FIRST_CHAR);

    Assert.assertEquals(State.PART_MATCH, machine.addKeyCode('k'));
    Assert.assertEquals('1', machine.getCharacter());
    Assert.assertEquals(1, machine.getSequenceLength());

    Assert.assertEquals(State.PART_MATCH, machine.addKeyCode('k'));
    Assert.assertEquals('2', machine.getCharacter());
    Assert.assertEquals(2, machine.getSequenceLength());

    Assert.assertEquals(State.PART_MATCH, machine.addKeyCode('k'));
    Assert.assertEquals('1', machine.getCharacter());
    Assert.assertEquals(2, machine.getSequenceLength());
  }

  @Test
  public void testSpecialKeySequenceAndReset() {
    KeyEventStateMachine machine = new KeyEventStateMachine();
    machine.addSpecialKeySequence(new int[] {'a'}, KeyCodes.SHIFT, 'A');

    Assert.assertEquals(State.NO_MATCH, machine.addKeyCode(KeyCodes.SHIFT));
    Assert.assertEquals(State.FULL_MATCH, machine.addKeyCode('a'));
    Assert.assertEquals('A', machine.getCharacter());

    machine.reset();
    Assert.assertEquals(State.RESET, machine.addKeyCode('z'));
    Assert.assertEquals(0, machine.getCharacter());
  }
}
