package main

import (
	"database/sql"
	"log"
	"net/http"

	"github.com/gin-gonic/gin"
	_ "github.com/lib/pq" // To register the driver.
)

type Product struct {
	Id          int     `json:"id"`
	Name        string  `json:"name"`
	Description string  `json:"description"`
	Price       float64 `json:"price"`
	Stock       int     `json:"stock"`
	Category    string  `json:"category"`
	CreatedAt   string  `json:"created_at"`
}

type Statut struct {
	Status string `json:"status"`
}

var db *sql.DB

func main() {
	var err error
	db, err = sql.Open("postgres", "postgres://postgres:pw@localhost/postgres?sslmode=disable")
	if err != nil {
		log.Fatal(err)
	}
	defer db.Close()
	if err := db.Ping(); err != nil {
		log.Fatal(err)
	}

	router := gin.Default()

	router.GET("/ping", ping)
	router.GET("/products", getProducts)
	router.POST("/products/:id/setName", setName)

	// Start the server on 8080
	err = router.Run(":8080")
	if err != nil {
		log.Fatal(err)
	}
}

func getProducts(c *gin.Context) {

	rows, err := db.Query("SELECT * FROM products")
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{
			"error": err.Error(),
		})
		return
	}
	defer rows.Close()

	var products []Product = make([]Product, 0)

	for rows.Next() {
		var p Product
		err := rows.Scan(
			&p.Id,
			&p.Name,
			&p.Description,
			&p.Price,
			&p.Stock,
			&p.Category,
			&p.CreatedAt,
		)
		if err != nil {
			c.JSON(http.StatusInternalServerError, gin.H{"error": err.Error()})
			return
		}

		products = append(products, p)
	}

	if err := rows.Err(); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": err.Error()})
		return
	}
	c.JSON(http.StatusOK, products)
}

func ping(c *gin.Context) {
	c.IndentedJSON(http.StatusOK, Statut{Status: "ok"})
}

func setName(c *gin.Context) {
	name := c.Query("name")
	id := c.Param("id")

	log.Println("id, name:", id, name)

	query, err := db.Query("UPDATE products SET name = $1 WHERE id = $2", name, id)
	if err != nil {
		log.Fatal(err)
	}
	defer query.Close()
	log.Println(query)
}
