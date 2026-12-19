# Bean Machine User Guide

**Bean Machine** lets you build a computer "brain" called a **neural network**. You can teach it to read
handwritten numbers, and test how well it learned.

This guide walks you through a whole science experiment:

> **Question:** If a network has more hidden layers, does it get better at reading numbers?
> Is there a point where adding more layers stops helping, or even makes it worse?

Don't know a word? Click **Help** at the top of the window to open the glossary. You can also hold your
mouse over any button for a tip.

---

## 1. Install and start the app

1. Ask a grown-up to download the installer for your computer from the project's
   [Releases page](https://github.com/glw011/feed-forward-neural-network/releases):
   - **Windows:** the file that ends in `.msi`. Double-click it and follow the steps.
   - **Mac:** the file that ends in `.dmg`. Open it and drag Bean Machine into Applications. The first time,
     right-click the app and choose **Open**.
   - **Linux:** the file that ends in `.deb`. Install it with `sudo apt install ./bean-machine-<version>.deb`.
2. Start **Bean Machine** from your Start menu or Applications folder.

You don't need to install anything else. Everything the app needs comes with it.

![The Home screen](images/guide/home.png)

The **Home** screen is where you start. You can make a new network, open one you saved, or get help.

---

## 2. Make your networks

For the experiment, you'll make **5 networks** that are the same except for one thing: how many
**hidden layers** they have. Changing just one thing at a time makes it a fair test.

| Name | Hidden layers |
|------|---------------|
| L0   | 0             |
| L1   | 1             |
| L2   | 2             |
| L3   | 3             |
| L4   | 4             |

For each one:

1. On the Home screen, click **Create a new network**.
2. Type the **name**, like `L2`.
3. Set **Hidden layers** to the right number. Leave **Neurons per layer** at 64.
4. Leave the training settings as they are.
5. Click **Create network**.

![Making a new network](images/guide/new-network.png)

The drawing on the right shows your network. Pictures go in on the left (784 pixels) and the answer comes
out on the right (10 digits). The blue boxes in the middle are the hidden layers.

After you click **Create network**, you'll see the network's own screen. It says **Untrained** because it
hasn't learned anything yet.

![A new, untrained network](images/guide/network-untrained.png)

---

## 3. Train each network

Training is how the network learns. It looks at 60,000 handwritten pictures, guesses each one, and fixes
itself a little every time it's wrong.

1. Open the **Train** tab.
2. Set **Number of trials** to **3**. Each trial trains the network again from the very start. Scientists
   repeat experiments because results change a little by luck.
3. Click **Start training**.

![Training in progress](images/guide/training.png)

The bars show how far along it is, and how much time is left. If you need to stop, click **Cancel**. The
network goes back to how it was before.

When all the trials are done, a box shows every trial's score. The network keeps the trial that did best.

![Training is done](images/guide/training-done.png)

Click **OK**, then click **Save**. Now the network says **Trained**, and you can see its score.

![A trained network](images/guide/network-trained.png)

Do this for all 5 networks.

---

## 4. Test a network

Every trial is tested automatically. You can also test any time on the **Test** tab:

1. Open the **Test** tab.
2. Click **Run test**.

The network reads 10,000 pictures it has **never seen before**, and you see how many it got right.

![Test results](images/guide/test.png)

---

## 5. Find your results and make a graph

You don't have to write anything down. Every time training finishes, Bean Machine adds the results to two
spreadsheet files:

- **`mnist-test_runs.csv`** has one line for each training run, with the average of its trials. **This is
  the one to graph.**
- **`mnist-test_trials.csv`** has one line for every single trial and test.

To find them, open any network's **Results** tab and click **Open results folder**.

![The Results tab](images/guide/results.png)

### Make the graph in Excel

1. Double-click `mnist-test_runs.csv` to open it in Excel.
2. Click the column letter above **hidden_layers**. Then hold **Ctrl** (**Cmd** on a Mac) and click the
   column letter above **avg_accuracy_pct**.
3. Click **Insert**, then **Scatter**, then **Scatter with Straight Lines and Markers**.
4. Give your chart a title, like "Accuracy vs. hidden layers".

Google Sheets and LibreOffice Calc work the same way: select the two columns, then insert a line or
scatter chart.

Your chart will look something like this. Yours will have your own numbers!

![A chart of accuracy vs. hidden layers](images/guide/chart.png)

**What do you notice?** Does the line keep going up? Where is it highest? Does it go down after that?

> **Tip:** each new training run adds a new line, so if you train a network again it shows up twice. That's
> fine, and it's more data! You can delete lines you don't want in your spreadsheet.

### More files for a deeper look

- On the **Test** tab, **Export details…** saves a file listing every picture the network got wrong.
- On the **Results** tab, pick a row and click **Export…**. Then choose **Learning curve** to save the score
  after every epoch, so you can graph how the network learned over time.

---

## 6. See the mistakes

On the **Test** tab, click **View mistakes…** to see every picture the network got wrong.

![Pictures the network got wrong](images/guide/mistakes.png)

- Click a picture to see it big, along with what the network guessed and how sure it was.
- Use the **←** and **→** arrow keys, or **Previous** and **Next**, to move between pictures.
- **Real digit** shows only pictures of one number. **Network guessed** shows only one kind of guess.
- Tick **Show the ones it got right instead** to see the pictures it read correctly.

![Pictures the network got right](images/guide/mistakes-correct.png)

Could *you* read all the pictures it got wrong? Some are really messy!

---

## 7. Try it yourself

Open the **Try It** tab and draw a number from 0 to 9 with your mouse. Make it big! The network guesses
while you draw.

![Drawing a digit](images/guide/try-it.png)

"What the network sees" shows your drawing shrunk down to 28 × 28 pixels, the same size as the pictures it
learned from. Click **Clear** to draw another one.

---

## 8. Saving and closing

Click **Save** (or press **Ctrl+S**) to save your network. If you try to close the app or open another
network without saving, Bean Machine asks first, and tells you exactly what you would lose:

![Save prompt](images/guide/save-prompt.png)

Your networks, results files, and history stay on your computer, in a folder called **Bean Machine** inside
your **Documents** folder. You can change that in **Settings**.

---

## 9. Other things you can change

- **Settings** (on the Home screen) has bigger text, dark colours, and where your files are kept.
- **Advanced** (top right) unlocks extra settings for bigger experiments: a different number of neurons for
  each layer, the training settings (epochs, batch size, learning rate), and the seed. You don't need it for
  the main experiment.
- **The keyboard** works everywhere: **Tab** moves to the next button or box, **Shift+Tab** goes back,
  **Enter** presses the main button (like **Start training** or **Run test**), and **F1** opens Help.

## 10. For grown-ups: using your own data

With **Advanced** on, an **Import…** button appears next to the dataset pickers on the New Network screen
and on the Test tab. It brings in other datasets, for example EMNIST letters or a set you made yourself:

- **A CSV file** with one example per line: the answer first (0, 1, 2, …), then the numbers 0–255. A
  header line is fine.
- **Two IDX files**, the images file and the labels file, in the original MNIST format (`.gz` or not).
  Select both at once.

The import window shows what it found, or which line or record is wrong. Then give the dataset a name,
choose whether it's for practice (training) or testing, and its picture size (filled in for you when the
numbers make a square, like 28 × 28). The files are copied into the `datasets` folder in your workspace.

- A network made from an imported practice set always learns from that set. Its input and output sizes
  come from the data.
- The Test tab lists every test set. The ones that don't fit the open network are greyed out, with the
  reason shown. Each training trial is tested on the test set chosen there.
- Results go into their own files named after the test set, e.g. `my-letters_runs.csv`.
