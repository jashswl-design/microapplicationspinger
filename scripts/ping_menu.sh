#!/bin/bash
# Interactive curl menu for MicroApplicationsPinger (ports 9090-9095)

while true
do
    echo ""
    echo "===== MicroApplicationsPinger (curl Menu) ====="
    echo "1) Ping a specific service (e.g., Service 1 -> Service 3)"
    echo "2) Ping a RANDOM service from a chosen service"
    echo "3) View a service's Received Pings Inbox (curl /messages)"
    echo "4) Check Live Container Status via Port 9090 (curl /status-text)"
    echo "5) Verify Tomcat webapps & Bridge DNS inside service1"
    echo "6) Exit"
    echo "Select an option (1-6):"
    read opt

    case $opt in
        1)
            echo "Enter SENDER service number (1-5):"
            read src
            echo "Enter TARGET service number (1-5, different from $src):"
            read dst
            PORT=`expr 9090 + $src`
            curl -s "http://localhost:$PORT/ping?target=$dst"
            ;;
        2)
            echo "Enter SENDER service number (1-5):"
            read src
            PORT=`expr 9090 + $src`
            curl -s "http://localhost:$PORT/ping?target=random"
            ;;
        3)
            echo "Enter service number to inspect inbox (1-5):"
            read svc
            PORT=`expr 9090 + $svc`
            curl -s "http://localhost:$PORT/messages"
            ;;
        4)
            curl -sf "http://localhost:9090/status-text"
            if [ $? -ne 0 ]
            then
                echo "ERROR: status-monitor on port 9090 is not responding!"
            fi
            ;;
        5)
            echo "--- Checking Tomcat unpacked ROOT.war in service1 ---"
            docker exec service1 ls -lrt /usr/local/tomcat/webapps/
            echo "--- Proving Docker Bridge DNS (microapp-net): service1 -> service2 ---"
            docker exec service1 ping -c 2 service2
            docker exec service1 curl -s "http://service2:8080/receive?from=Service%201%20Direct"
            ;;
        6)
            echo "Exiting MicroApplicationsPinger menu."
            exit 0
            ;;
        *)
            echo "Invalid option. Please select 1 to 6."
            ;;
    esac
done