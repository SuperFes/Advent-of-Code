(defn compare-halves [n]
  "Compares the left and right halves of a positive integer n.
   Returns n if equal."
  (let [
        s (str n)
        len (count s)

        mid-idx (quot len 2)

        left-s (subs s 0 mid-idx)
        right-s (subs s (+ mid-idx (mod len 2)))]

    (if (and (= (mod len 2) 0) (= left-s right-s))
      n
      0
    )))

(defn compare-parts [n]
  "Compares string, returns n if the pattern repeats."
  (let [
        s (str n)
        len (count s)]
    (loop [k 1]
      (if (<= k (quot len 2))
        (let [prefix (subs s 0 k)
              num-repetitions (/ len k)
              full-repetition (apply str (repeat num-repetitions prefix))]
          (if (= s full-repetition)
            n
            (recur (inc k))))
        false))))

(defn fuck-this-is-annoying [range-str]
  (let [parts (clojure.string/split range-str #"-")]
    (case (count parts)
      2 (let [start (Long/parseLong (first parts))
              end (Long/parseLong (second parts))]
          (range start (inc end)))
      (list)
      )
  ))

(defn parse-ranges [input-line]
  "Takes a comma-separated string of ranges (e.g., '1-3,5,10-12')
   and returns a sequence of individual integers."
  (if (or (nil? input-line) (clojure.string/blank? input-line))
    []
    (let [ranges (clojure.string/split input-line #",")
          vecs (mapcat fuck-this-is-annoying ranges)]
      vecs)
    ))


(defn process-file-ranges [filename]
  "Reads a file line-by-line, applying the robust parse-ranges to each line."
  (try
    (with-open [rdr (clojure.java.io/reader filename)]
      (let [vecs
       (vec (map parse-ranges (line-seq rdr)))]
        vecs)
      )

    (catch java.io.FileNotFoundException e
      (println (str "Error: File not found at " filename))
      nil)
    (catch Exception e
      (println (str "An unexpected error occurred: " (.getMessage e)))
      nil)))

(defn process-input [filename]
  (let [vecs (process-file-ranges filename)
        all-numbers (apply concat vecs)]
    all-numbers
    ))

(defn safe-add [x y]
  (+ (or x 0) (or y 0)))

; Entry point for the script
(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [vecs (process-input (first args))
          nums1 (map compare-halves vecs)
          nums2 (map compare-parts vecs)]
      (let [total1 (reduce safe-add nums1)
            total2 (reduce safe-add nums2)]
        (println "\nTotal: " total1)
        (println "Total 2: " total2)
        ))
    (println "Usage: clojure -M <script-name.clj> <input-file>"))
  )
